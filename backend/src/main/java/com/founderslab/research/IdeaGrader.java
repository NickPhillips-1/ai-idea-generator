package com.founderslab.research;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class IdeaGrader {

    public static final String STRONG = "Strong";
    public static final String MODERATE = "Moderate";
    public static final String WEAK = "Weak";
    public static final String INSUFFICIENT = "Insufficient";

    public enum EvidenceSource {
        QUESTIONNAIRES,
        CENSUS,
        CUSTOMER
    }

    private static final Pattern SECTION_C = Pattern.compile("(?m)^#{1,3}\\s*C\\.\\s.*?(?=^#{1,3}\\s*D\\.\\s)", Pattern.DOTALL);
    private static final Pattern QUESTION = Pattern.compile("(?m)^(?:\\*\\*)?(\\d{1,2})\\.\\s+");
    private static final Pattern EXCITEMENT = Pattern.compile("(?i)excitement\\s+(\\d+(?:\\.\\d+)?)");
    private static final Pattern SLASH_RATING = Pattern.compile("(\\d+(?:\\.\\d+)?)\\s*/\\s*5");
    private static final Pattern WORD = Pattern.compile("[a-z0-9]+");
    private static final Pattern TAGGED = Pattern.compile("\\[(?i:confirm|inferred|fill in|pattern|said)]");
    private static final Pattern NOTICE_CITE = Pattern.compile("(?i)^q(12|13|17|1|2|4|5|6):");
    private static final Pattern GENERATED_PREFIX = Pattern.compile("(?i)^generated\\b\\s*(?:[\\u2014\\u2013-]+\\s*)?");
    private static final Set<String> IGNORE = Set.of(
            "about", "after", "again", "against", "already", "also", "always", "another", "application",
            "applications", "because", "before", "being", "better", "build", "building", "business",
            "businesses", "class", "clever", "community", "company", "consumer", "could", "create",
            "customer", "customers", "demand", "device", "devices", "digital", "does", "doing", "evidence",
            "every", "fascinates", "genuine", "hardware", "health", "industry", "interest", "interests",
            "listed", "make", "making", "market", "markets", "might", "online", "other", "people",
            "physical", "platform", "practical", "problem", "problems", "product", "products", "project",
            "projects", "proof", "reading", "really", "science", "screenshots", "scrolling", "service",
            "services", "should", "software", "solution", "solutions", "something", "startup", "startups",
            "still", "subscriptions", "system", "systems", "technology", "their", "there", "these",
            "thing", "things", "those", "through", "tools", "using", "users", "which", "while", "would"
    );

    private IdeaGrader() {
    }

    public static List<IdeaGrade> grade(String interpretation, Map<String, String> questionnaires) {
        List<String> ideas = ideas(interpretation);
        List<IdeaGrade> grades = new ArrayList<>();
        for (String idea : ideas) {
            FounderGrade nick = fit("Nick", questionnaires.get("Nick"), idea);
            FounderGrade paul = fit("Paul", questionnaires.get("Paul"), idea);
            FounderGrade zach = fit("Zach", questionnaires.get("Zach"), idea);
            grades.add(new IdeaGrade(
                    idea,
                    nick,
                    paul,
                    zach,
                    marketFit(EvidenceSource.QUESTIONNAIRES, null, null, null),
                    forUs(nick, paul, zach),
                    marketGrade()
            ));
        }
        return grades;
    }

    public static FounderGrade marketFit(EvidenceSource source, String want, String make, String cost) {
        if (source != EvidenceSource.CUSTOMER) {
            String basis = source == EvidenceSource.CENSUS
                    ? "Insufficient. Census establishment counts are market structure. They are not a person who wants this, and they cannot raise this grade. Growth is not observed. The cost path is unknown, and no runway or margin is invented. Recruiting users by hand is the next step. Founders still decide. A grade does not record verification_status and does not authorize ADVANCE."
                    : "These answers show what the founders want to work on. They do not show that a customer wants this. Growth has not been seen. Cost, runway, and margin are unknown. Talking to users and trying a small version is the next step, and that work does not raise this. The founders still decide.";
            return new FounderGrade(INSUFFICIENT, basis, List.of());
        }
        if (!known(want) || !known(make) || !known(cost)) {
            return new FounderGrade(
                    INSUFFICIENT,
                    "Insufficient. A material category is unknown, so this stays Insufficient instead of averaging the gap away. People wanting this, a build path, and a cost path each have to be known. No runway or margin is invented. Growth is not this band. Founders still decide. A grade does not record verification_status and does not authorize ADVANCE.",
                    List.of()
            );
        }
        String band = weakest(want, make, cost);
        return new FounderGrade(
                band,
                band + ". Capped by the weakest of whether people want this, whether it can be built, and whether the cost path is known. Growth is not this band. Founders still decide. A grade does not record verification_status and does not authorize ADVANCE.",
                List.of()
        );
    }

    private static FounderGrade forUs(FounderGrade nick, FounderGrade paul, FounderGrade zach) {
        List<FounderGrade> founders = List.of(nick, paul, zach);
        String basis = "Nick " + nick.band() + ", Paul " + paul.band() + ", Zach " + zach.band()
                + ". This does not change product-market fit and does not authorize ADVANCE.";
        boolean weak = founders.stream().anyMatch(grade -> WEAK.equals(grade.band()));
        long strong = founders.stream().filter(grade -> STRONG.equals(grade.band())).count();
        long moderateOrBetter = founders.stream()
                .filter(grade -> STRONG.equals(grade.band()) || MODERATE.equals(grade.band()))
                .count();
        if (weak) {
            return new FounderGrade(WEAK, basis, groupCitations(founders.stream().filter(grade -> WEAK.equals(grade.band())).toList()));
        }
        if (strong >= 2) {
            return new FounderGrade(STRONG, basis, groupCitations(founders.stream().filter(grade -> STRONG.equals(grade.band())).toList()));
        }
        if (moderateOrBetter >= 2) {
            return new FounderGrade(MODERATE, basis, groupCitations(founders.stream()
                    .filter(grade -> STRONG.equals(grade.band()) || MODERATE.equals(grade.band()))
                    .toList()));
        }
        return new FounderGrade(INSUFFICIENT, basis, List.of());
    }

    private static FounderGrade marketGrade() {
        return new FounderGrade(
                INSUFFICIENT,
                "No sourced market structure is on this chat. The questionnaires are not a market, and Census was not called. This line does not change product-market fit and does not authorize ADVANCE.",
                List.of()
        );
    }

    private static List<String> groupCitations(List<FounderGrade> determining) {
        List<String> chosen = new ArrayList<>();
        boolean[] gaveOther = new boolean[determining.size()];
        for (int i = 0; i < determining.size() && chosen.size() < 3; i++) {
            for (String citation : determining.get(i).citations()) {
                if (boundaryCite(citation)) {
                    chosen.add(citation);
                    break;
                }
            }
        }
        for (int rank = 1; rank <= 3 && chosen.size() < 3; rank++) {
            for (int i = 0; i < determining.size() && chosen.size() < 3; i++) {
                if (gaveOther[i]) {
                    continue;
                }
                for (String citation : determining.get(i).citations()) {
                    if (boundaryCite(citation) || citationRank(citation) != rank) {
                        continue;
                    }
                    chosen.add(citation);
                    gaveOther[i] = true;
                    break;
                }
            }
        }
        return List.copyOf(chosen);
    }

    private static boolean boundaryCite(String citation) {
        return citation.toLowerCase(Locale.ROOT).startsWith("firm boundary:");
    }

    private static int citationRank(String citation) {
        String lower = citation.toLowerCase(Locale.ROOT);
        if (boundaryCite(citation)) {
            return 0;
        }
        if (lower.startsWith("q16:") || lower.startsWith("q19:") || lower.startsWith("q21:")) {
            return 1;
        }
        if (lower.startsWith("step 4:")) {
            Double rating = rating(citation);
            return rating != null && rating >= 4 ? 1 : 3;
        }
        if (NOTICE_CITE.matcher(lower).lookingAt() || lower.startsWith("step 2:")) {
            return 2;
        }
        return 4;
    }

    private static FounderGrade fit(String name, String questionnaire, String idea) {
        if (!answered(questionnaire)) {
            return insufficient("No confirmed questionnaire answers.");
        }
        List<Passage> passages = passages(questionnaire);
        if (passages.isEmpty()) {
            return insufficient("No confirmed questionnaire answers.");
        }
        Needles needles = needles(idea);
        if (needles.words().isEmpty() && needles.pairs().isEmpty()) {
            return insufficient("This idea is only broad words, such as software or health. Those words are not a grade.");
        }
        List<Passage> hits = passages.stream().filter(passage -> passage.hits(needles)).toList();
        if (hits.isEmpty()) {
            return insufficient("No confirmed answer shows that " + name + " wants this or is close to it.");
        }
        List<String> citations = citations(hits, needles);
        if (hits.stream().anyMatch(passage -> passage.kind == Kind.BOUNDARY)) {
            return new FounderGrade(WEAK, "A firm boundary in " + name + "'s questionnaire covers this.", citations);
        }
        boolean want = hits.stream().anyMatch(passage -> passage.kind == Kind.WANT);
        boolean notice = hits.stream().anyMatch(passage -> passage.kind == Kind.NOTICE);
        boolean mild = hits.stream().anyMatch(passage -> passage.kind == Kind.MILD);
        if (mild && !want) {
            return new FounderGrade(WEAK, name + " rated this as casual, and did not also say they want to build it.", citations);
        }
        if (want && notice) {
            return new FounderGrade(
                    STRONG,
                    name + " wants to build this, and a separate answer shows they are already close to it. Skills and time already spent do not count.",
                    citations
            );
        }
        if (want) {
            return new FounderGrade(
                    MODERATE,
                    name + " wants to build this. No answer shows they are already close to it, so this stays Moderate.",
                    citations
            );
        }
        if (notice) {
            return new FounderGrade(
                    MODERATE,
                    name + " is already close to this. They have not said they want to build it, so this stays Moderate.",
                    citations
            );
        }
        return insufficient("The only overlap is time or money already spent. That is not a grade.");
    }

    private static FounderGrade insufficient(String basis) {
        return new FounderGrade(INSUFFICIENT, basis, List.of());
    }

    private static boolean answered(String text) {
        if (text == null) {
            return false;
        }
        String stripped = text.strip();
        return stripped.length() >= 40 && !stripped.equalsIgnoreCase("testing");
    }

    private static List<String> ideas(String interpretation) {
        List<String> found = new ArrayList<>();
        if (interpretation != null) {
            for (String line : interpretation.split("\\R")) {
                String trimmed = line.strip();
                if (trimmed.regionMatches(true, 0, "Idea:", 0, 5)) {
                    addName(found, trimmed.substring(5));
                }
            }
        }
        if (found.isEmpty()) {
            addName(found, interpretation == null ? "" : interpretation);
        }
        return found;
    }

    private static void addName(List<String> found, String body) {
        String name = clipName(body);
        if (!name.isEmpty()) {
            found.add(name);
        }
    }

    private static String clipName(String body) {
        String stripped = GENERATED_PREFIX.matcher(body.strip()).replaceFirst("").strip();
        if (stripped.isEmpty()) {
            return "";
        }
        String[] parts = stripped.split("\\s+");
        StringBuilder name = new StringBuilder();
        int limit = Math.min(8, parts.length);
        for (int i = 0; i < limit; i++) {
            if (i > 0) {
                name.append(' ');
            }
            name.append(parts[i]);
        }
        return name.toString();
    }

    private static List<Passage> passages(String questionnaire) {
        String step2 = between(questionnaire, "STEP 2", "STEP 3", "STEP 4", "WHAT HAPPENS NEXT");
        String step4 = between(questionnaire, "STEP 4", "WHAT HAPPENS NEXT");
        String step1 = before(questionnaire, "STEP 2", "STEP 3", "STEP 4", "WHAT HAPPENS NEXT");
        step1 = SECTION_C.matcher(step1).replaceAll("");
        List<Passage> passages = new ArrayList<>();
        addQuestions(step1, passages);
        addNotice(step2, "step 2", passages);
        addPicks(step4, passages);
        return passages;
    }

    private static void addQuestions(String text, List<Passage> passages) {
        Matcher matcher = QUESTION.matcher(text);
        List<Integer> starts = new ArrayList<>();
        List<Integer> numbers = new ArrayList<>();
        while (matcher.find()) {
            starts.add(matcher.start());
            numbers.add(Integer.parseInt(matcher.group(1)));
        }
        for (int i = 0; i < starts.size(); i++) {
            int end = i + 1 < starts.size() ? starts.get(i + 1) : text.length();
            int number = numbers.get(i);
            String block = text.substring(starts.get(i), end);
            String answer = answer(block);
            if (answer.isBlank() || answer.equalsIgnoreCase("n/a") || answer.equalsIgnoreCase("na")) {
                continue;
            }
            if (number == 23) {
                for (String line : answer.split("\\R")) {
                    if (tagged(line) || !line.toUpperCase(Locale.ROOT).contains("FIRM BOUNDARY")) {
                        continue;
                    }
                    passages.add(new Passage(Kind.BOUNDARY, "firm boundary", line.strip()));
                }
                continue;
            }
            Kind kind = kind(number);
            if (kind == Kind.SKIP || tagged(answer)) {
                continue;
            }
            passages.add(new Passage(kind, "Q" + number, answer));
        }
    }

    private static void addNotice(String text, String label, List<Passage> passages) {
        String answer = untagged(text);
        if (!answer.isBlank()) {
            passages.add(new Passage(Kind.NOTICE, label, answer));
        }
    }

    private static void addPicks(String text, List<Passage> passages) {
        for (String raw : text.split("\\R")) {
            String line = raw.strip();
            if (line.isEmpty() || tagged(line)) {
                continue;
            }
            Double rating = rating(line);
            if (rating == null) {
                continue;
            }
            Kind kind = rating >= 4 ? Kind.WANT : Kind.MILD;
            passages.add(new Passage(kind, "step 4", line));
        }
    }

    private static Kind kind(int number) {
        return switch (number) {
            case 1, 2, 4, 5, 6, 12, 13, 17 -> Kind.NOTICE;
            case 3 -> Kind.SUNK;
            case 16, 19, 21 -> Kind.WANT;
            default -> Kind.SKIP;
        };
    }

    private static String answer(String block) {
        int mark = block.indexOf('?');
        String body = mark >= 0 ? block.substring(mark + 1) : block;
        StringBuilder kept = new StringBuilder();
        for (String line : body.split("\\R")) {
            String stripped = line.strip();
            String cleaned = stripped.replace("*", "").strip();
            if (cleaned.isEmpty() || tagged(stripped) || cleaned.endsWith("?") || QUESTION.matcher(cleaned).lookingAt()) {
                continue;
            }
            kept.append(cleaned).append('\n');
        }
        return kept.toString().strip();
    }

    private static String untagged(String text) {
        StringBuilder kept = new StringBuilder();
        for (String line : text.split("\\R")) {
            if (!tagged(line)) {
                kept.append(line.strip()).append('\n');
            }
        }
        return kept.toString().strip();
    }

    private static boolean tagged(String text) {
        return TAGGED.matcher(text).find();
    }

    private static Double rating(String line) {
        Matcher excitement = EXCITEMENT.matcher(line);
        if (excitement.find()) {
            return Double.parseDouble(excitement.group(1));
        }
        Matcher slash = SLASH_RATING.matcher(line);
        if (slash.find()) {
            return Double.parseDouble(slash.group(1));
        }
        return null;
    }

    private static String before(String text, String... headings) {
        int cut = text.length();
        for (String heading : headings) {
            int index = headingAt(text, heading, 0);
            if (index >= 0 && index < cut) {
                cut = index;
            }
        }
        return text.substring(0, cut);
    }

    private static String between(String text, String start, String... ends) {
        int heading = headingAt(text, start, 0);
        if (heading < 0) {
            return "";
        }
        int from = text.indexOf('\n', heading);
        from = from < 0 ? text.length() : from + 1;
        int to = text.length();
        for (String end : ends) {
            int index = headingAt(text, end, from);
            if (index >= 0 && index < to) {
                to = index;
            }
        }
        return text.substring(from, to);
    }

    private static int headingAt(String text, String title, int from) {
        Matcher matcher = Pattern.compile("(?m)^#{1,3}\\s*" + Pattern.quote(title) + "\\b").matcher(text);
        if (matcher.find(from)) {
            return matcher.start();
        }
        return -1;
    }

    private static Needles needles(String idea) {
        List<String> words = words(idea);
        Set<String> distinctive = new LinkedHashSet<>();
        Set<String> pairs = new LinkedHashSet<>();
        for (String word : words) {
            if (word.length() >= 5 && !IGNORE.contains(word)) {
                distinctive.add(word);
            }
        }
        for (int i = 0; i + 1 < words.size(); i++) {
            String left = words.get(i);
            String right = words.get(i + 1);
            if (left.length() >= 3 && right.length() >= 3 && !IGNORE.contains(left) && !IGNORE.contains(right)) {
                pairs.add(left + " " + right);
            }
        }
        return new Needles(distinctive, pairs);
    }

    private static List<String> words(String text) {
        List<String> words = new ArrayList<>();
        Matcher matcher = WORD.matcher(text.toLowerCase(Locale.ROOT));
        while (matcher.find()) {
            words.add(matcher.group());
        }
        return words;
    }

    private static List<String> citations(List<Passage> hits, Needles needles) {
        List<String> citations = new ArrayList<>();
        for (Kind kind : List.of(Kind.BOUNDARY, Kind.WANT, Kind.NOTICE, Kind.MILD)) {
            for (Passage hit : hits) {
                if (hit.kind == kind && citations.size() < 3) {
                    citations.add(hit.label + ": " + excerpt(hit.text, needles));
                }
            }
        }
        return List.copyOf(citations);
    }

    private static String excerpt(String text, Needles needles) {
        String flat = text.replaceAll("\\s+", " ").strip();
        String lower = flat.toLowerCase(Locale.ROOT);
        int at = -1;
        for (String pair : needles.pairs()) {
            at = lower.indexOf(pair);
            if (at >= 0) {
                break;
            }
        }
        if (at < 0) {
            for (String word : needles.words()) {
                at = indexOfWord(lower, word);
                if (at >= 0) {
                    break;
                }
            }
        }
        if (at < 0) {
            at = 0;
        }
        int start = Math.max(0, at - 40);
        int end = Math.min(flat.length(), at + 100);
        String slice = flat.substring(start, end).strip();
        if (start > 0) {
            slice = "…" + slice;
        }
        if (end < flat.length()) {
            slice = slice + "…";
        }
        return slice;
    }

    private static int indexOfWord(String lower, String token) {
        Matcher matcher = WORD.matcher(lower);
        while (matcher.find()) {
            if (same(token, matcher.group())) {
                return matcher.start();
            }
        }
        return -1;
    }

    private static boolean known(String band) {
        return STRONG.equals(band) || MODERATE.equals(band) || WEAK.equals(band);
    }

    private static String weakest(String... bands) {
        List<String> order = List.of(INSUFFICIENT, WEAK, MODERATE, STRONG);
        String worst = STRONG;
        for (String band : bands) {
            if (!order.contains(band)) {
                return INSUFFICIENT;
            }
            if (order.indexOf(band) < order.indexOf(worst)) {
                worst = band;
            }
        }
        return worst;
    }

    private enum Kind {
        WANT,
        NOTICE,
        SUNK,
        MILD,
        BOUNDARY,
        SKIP
    }

    private record Needles(Set<String> words, Set<String> pairs) {
    }

    private record Passage(Kind kind, String label, String text) {
        boolean hits(Needles needles) {
            List<String> mine = words(text);
            Set<String> minePairs = new LinkedHashSet<>();
            for (int i = 0; i + 1 < mine.size(); i++) {
                minePairs.add(mine.get(i) + " " + mine.get(i + 1));
            }
            for (String pair : needles.pairs()) {
                if (minePairs.contains(pair)) {
                    return true;
                }
            }
            for (String token : needles.words()) {
                for (String word : mine) {
                    if (same(token, word)) {
                        return true;
                    }
                }
            }
            return false;
        }
    }

    private static boolean same(String left, String right) {
        if (left.equals(right)) {
            return true;
        }
        String shorter = left.length() <= right.length() ? left : right;
        String longer = left.length() <= right.length() ? right : left;
        return shorter.length() >= 5 && longer.startsWith(shorter);
    }
}
