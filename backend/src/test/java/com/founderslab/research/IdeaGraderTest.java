package com.founderslab.research;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class IdeaGraderTest {

    @Test
    void emptyAndPlaceholderQuestionnairesAreInsufficient() {
        IdeaGrade grade = grade("Idea: a home mushroom grow kit", Map.of(
                "Nick", "Testing",
                "Paul", "   ",
                "Zach", "Testing"
        )).getFirst();

        assertEquals(IdeaGrader.INSUFFICIENT, grade.nick().band());
        assertEquals("No confirmed questionnaire answers.", grade.nick().basis());
        assertEquals(IdeaGrader.INSUFFICIENT, grade.paul().band());
        assertEquals(IdeaGrader.INSUFFICIENT, grade.zach().band());
        assertTrue(grade.nick().citations().isEmpty());
    }

    @Test
    void wantAndLivedProximityAreStrong() {
        FounderGrade paul = grade("Idea: a home mushroom grow kit", Map.of(
                "Paul", questionnaire("""
                        **1. What holds your attention?**
                        I cook mushrooms every week.
                        **21. What would you build a business around?**
                        A mushroom grow kit for home cooks.
                        """),
                "Nick", "Testing",
                "Zach", "Testing"
        )).getFirst().paul();

        assertEquals(IdeaGrader.STRONG, paul.band());
        assertEquals(
                "Paul wants to build this, and a separate answer shows they are already close to it. Skills and time already spent do not count.",
                paul.basis()
        );
        assertTrue(paul.citations().stream().anyMatch(citation -> citation.startsWith("Q21:")));
        assertTrue(paul.citations().stream().anyMatch(citation -> citation.startsWith("Q1:")));
    }

    @Test
    void aCleverIdeaWithoutProximityStaysModerate() {
        FounderGrade paul = grade("Idea: a mushroom spectrometer", Map.of(
                "Paul", questionnaire("""
                        **21. What would you build a business around?**
                        A mushroom spectrometer for labs.
                        """),
                "Nick", "Testing",
                "Zach", "Testing"
        )).getFirst().paul();

        assertEquals(IdeaGrader.MODERATE, paul.band());
    }

    @Test
    void sunkTimeIsNotAGrade() {
        FounderGrade nick = grade("Idea: a scheduling application for shops", Map.of(
                "Nick", questionnaire("""
                        **3. Where have you spent your time?**
                        I have spent months building a scheduling application.
                        """),
                "Paul", "Testing",
                "Zach", "Testing"
        )).getFirst().nick();

        assertEquals(IdeaGrader.INSUFFICIENT, nick.band());
        assertEquals("The only overlap is time or money already spent. That is not a grade.", nick.basis());
    }

    @Test
    void skillsAndJobHistoryAreNotInterests() {
        FounderGrade paul = grade("Idea: a gastroparesis clinic device", Map.of(
                "Paul", questionnaire("""
                        ### C. Knowledge, experience and access
                        **7. What do you understand?**
                        I understand gastroparesis clinics from my hospital job.
                        ### D. Frustrations and problems
                        **12. What frustrates you?**
                        My lip splits every winter.
                        """),
                "Nick", "Testing",
                "Zach", "Testing"
        )).getFirst().paul();

        assertEquals(IdeaGrader.INSUFFICIENT, paul.band());
    }

    @Test
    void categoryWordsAreNotAGrade() {
        FounderGrade nick = grade("Idea: a health technology software business", Map.of(
                "Nick", questionnaire("""
                        **1. What holds your attention?**
                        I like health and technology and software businesses.
                        **21. What would you build a business around?**
                        A health technology software business.
                        """),
                "Paul", "Testing",
                "Zach", "Testing"
        )).getFirst().nick();

        assertEquals(IdeaGrader.INSUFFICIENT, nick.band());
        assertEquals("This idea is only broad words, such as software or health. Those words are not a grade.", nick.basis());
    }

    @Test
    void aFirmBoundaryCapsTheGrade() {
        FounderGrade nick = grade("Idea: a home mushroom grow kit", Map.of(
                "Nick", questionnaire("""
                        **1. What holds your attention?**
                        I cook mushrooms every week.
                        **21. What would you build a business around?**
                        A mushroom grow kit for home cooks.
                        **23. What would you rather not pursue?**
                        FIRM BOUNDARY: mushroom products of any kind.
                        """),
                "Paul", "Testing",
                "Zach", "Testing"
        )).getFirst().nick();

        assertEquals(IdeaGrader.WEAK, nick.band());
        assertTrue(nick.citations().getFirst().startsWith("firm boundary:"));
    }

    @Test
    void mildExcitementStaysWeak() {
        FounderGrade paul = grade("Idea: hip hop events", Map.of(
                "Paul", questionnaire("""
                        ## STEP 2 — DIGITAL INTEREST SCAN
                        Interest: Hip hop
                        ## STEP 4 — WRAP-UP
                        5. Hip hop events Excitement 3.5: I casually like these things
                        """),
                "Nick", "Testing",
                "Zach", "Testing"
        )).getFirst().paul();

        assertEquals(IdeaGrader.WEAK, paul.band());
    }

    @Test
    void confirmTagsAreNotConfirmedAnswers() {
        String nickAnswers = questionnaire("""
                **1. What holds your attention?**
                Mushroom kits. [Confirm]
                **21. What would you build a business around?**
                A mushroom grow kit. [Confirm]
                """);
        FounderGrade nick = grade("Idea: a home mushroom grow kit", Map.of(
                "Nick", nickAnswers,
                "Paul", "Testing",
                "Zach", "Testing"
        )).getFirst().nick();

        assertEquals(IdeaGrader.INSUFFICIENT, nick.band());
        assertEquals("No confirmed questionnaire answers.", nick.basis());
    }

    @Test
    void eachIdeaLineGetsItsOwnGrade() {
        List<IdeaGrade> grades = grade("""
                Idea: a home mushroom grow kit
                Idea: a gastroparesis clinic device
                """, Map.of(
                "Paul", questionnaire("""
                        **1. What holds your attention?**
                        I cook mushrooms every week.
                        **21. What would you build a business around?**
                        A mushroom grow kit for home cooks.
                        ### C. Knowledge, experience and access
                        **7. What do you understand?**
                        I understand gastroparesis clinics from my hospital job.
                        ### D. Frustrations and problems
                        **12. What frustrates you?**
                        Cold mornings.
                        """),
                "Nick", "Testing",
                "Zach", "Testing"
        ));

        assertEquals(2, grades.size());
        assertEquals("a home mushroom grow kit", grades.get(0).idea());
        assertEquals(IdeaGrader.STRONG, grades.get(0).paul().band());
        assertEquals("a gastroparesis clinic device", grades.get(1).idea());
        assertEquals(IdeaGrader.INSUFFICIENT, grades.get(1).paul().band());
        assertEquals(IdeaGrader.INSUFFICIENT, grades.get(0).productMarketFit().band());
        assertEquals(IdeaGrader.INSUFFICIENT, grades.get(1).productMarketFit().band());
    }

    @Test
    void questionnaireAndCensusEvidenceCannotBeStrongProductMarketFit() {
        FounderGrade questionnaires = IdeaGrader.marketFit(
                IdeaGrader.EvidenceSource.QUESTIONNAIRES,
                IdeaGrader.STRONG,
                IdeaGrader.STRONG,
                IdeaGrader.STRONG
        );
        FounderGrade census = IdeaGrader.marketFit(
                IdeaGrader.EvidenceSource.CENSUS,
                IdeaGrader.STRONG,
                IdeaGrader.STRONG,
                IdeaGrader.STRONG
        );

        assertEquals(IdeaGrader.INSUFFICIENT, questionnaires.band());
        assertEquals(IdeaGrader.INSUFFICIENT, census.band());
        assertTrue(questionnaires.basis().contains("The founders still decide."));
        assertTrue(questionnaires.basis().contains("Growth has not been seen."));
        assertTrue(census.basis().contains("Census establishment counts"));
    }

    @Test
    void anUnknownCategoryCapsProductMarketFit() {
        FounderGrade unknown = IdeaGrader.marketFit(
                IdeaGrader.EvidenceSource.CUSTOMER,
                IdeaGrader.STRONG,
                null,
                IdeaGrader.MODERATE
        );
        FounderGrade capped = IdeaGrader.marketFit(
                IdeaGrader.EvidenceSource.CUSTOMER,
                IdeaGrader.WEAK,
                IdeaGrader.STRONG,
                IdeaGrader.STRONG
        );
        FounderGrade strong = IdeaGrader.marketFit(
                IdeaGrader.EvidenceSource.CUSTOMER,
                IdeaGrader.STRONG,
                IdeaGrader.STRONG,
                IdeaGrader.STRONG
        );

        assertEquals(IdeaGrader.INSUFFICIENT, unknown.band());
        assertEquals(IdeaGrader.WEAK, capped.band());
        assertEquals(IdeaGrader.STRONG, strong.band());
        assertTrue(strong.basis().contains("does not authorize ADVANCE"));
    }

    @Test
    void oneStrongFounderIsNotEnoughForUs() {
        IdeaGrade grade = grade("Idea: a home mushroom grow kit", Map.of(
                "Paul", questionnaire("""
                        **1. What holds your attention?**
                        I cook mushrooms every week.
                        **21. What would you build a business around?**
                        A mushroom grow kit for home cooks.
                        """),
                "Nick", "Testing",
                "Zach", "Testing"
        )).getFirst();

        assertEquals(IdeaGrader.STRONG, grade.paul().band());
        assertEquals(IdeaGrader.INSUFFICIENT, grade.forUs().band());
        assertTrue(grade.forUs().citations().isEmpty());
        assertEquals(IdeaGrader.INSUFFICIENT, grade.market().band());
        assertEquals(IdeaGrader.INSUFFICIENT, grade.productMarketFit().band());
        assertTrue(grade.market().basis().contains("not a market"));
        assertTrue(!grade.market().basis().equals(grade.productMarketFit().basis()));
    }

    @Test
    void twoStrongFoundersAreStrongForUs() {
        String answers = questionnaire("""
                **1. What holds your attention?**
                I cook mushrooms every week.
                **21. What would you build a business around?**
                A mushroom grow kit for home cooks.
                """);
        IdeaGrade grade = grade("Idea: a home mushroom grow kit", Map.of(
                "Nick", answers,
                "Paul", answers,
                "Zach", "Testing"
        )).getFirst();

        assertEquals(IdeaGrader.STRONG, grade.forUs().band());
        assertTrue(grade.forUs().basis().contains("Nick Strong"));
        assertTrue(grade.forUs().basis().contains("Paul Strong"));
        assertTrue(grade.forUs().basis().contains("does not authorize ADVANCE"));
    }

    @Test
    void twoModerateFoundersAreModerateForUs() {
        String answers = questionnaire("""
                **21. What would you build a business around?**
                A mushroom grow kit for home cooks.
                """);
        IdeaGrade grade = grade("Idea: a home mushroom grow kit", Map.of(
                "Nick", answers,
                "Paul", answers,
                "Zach", "Testing"
        )).getFirst();

        assertEquals(IdeaGrader.MODERATE, grade.forUs().band());
    }

    @Test
    void aWeakFounderKeepsForUsWeakAndKeepsTheBoundaryCite() {
        IdeaGrade grade = grade("Idea: a home mushroom grow kit", Map.of(
                "Nick", questionnaire("""
                        ## STEP 4 — WRAP-UP
                        Excitement 1: mushroom kits in the garage
                        Excitement 2: mushroom kits on the shelf
                        Excitement 3: mushroom kits by the window
                        """),
                "Paul", questionnaire("""
                        **23. What would you rather not pursue?**
                        FIRM BOUNDARY: mushroom products of any kind.
                        """),
                "Zach", "Testing"
        )).getFirst();

        assertEquals(IdeaGrader.WEAK, grade.nick().band());
        assertEquals(3, grade.nick().citations().size());
        assertEquals(IdeaGrader.WEAK, grade.paul().band());
        assertEquals(IdeaGrader.WEAK, grade.forUs().band());
        assertTrue(grade.forUs().citations().getFirst().startsWith("firm boundary:"));
        assertTrue(grade.forUs().citations().stream().anyMatch(citation -> citation.startsWith("step 4:")));
        assertTrue(grade.forUs().citations().size() <= 3);
    }

    @Test
    void theNameIsEightWordsAndTheEssayIsNotGraded() {
        Map<String, String> questionnaires = Map.of(
                "Paul", questionnaire("""
                        **1. What holds your attention?**
                        I cook mushrooms every week.
                        **16. What do you want?**
                        I want a treatment like TMS.
                        **21. What would you build a business around?**
                        A mushroom grow kit for home cooks.
                        """),
                "Nick", "Testing",
                "Zach", "Testing"
        );

        IdeaGrade mushrooms = grade(
                "Idea: Generated — a home mushroom grow kit plus a long essay about treatment",
                questionnaires
        ).getFirst();
        assertEquals("a home mushroom grow kit plus a long", mushrooms.idea());
        assertEquals(IdeaGrader.STRONG, mushrooms.paul().band());

        IdeaGrade dashboard = grade(
                "Idea: daily health dashboard extra words here keep going now treatment protocol",
                questionnaires
        ).getFirst();
        assertEquals("daily health dashboard extra words here keep going", dashboard.idea());
        assertEquals(IdeaGrader.INSUFFICIENT, dashboard.paul().band());

        String answered = questionnaire("""
                **1. What holds your attention?**
                I cook mushrooms every week and keep notes.
                """);
        IdeaGrade reading = grade(
                "This reading is not proof that a customer has the problem.",
                Map.of("Nick", answered, "Paul", answered, "Zach", answered)
        ).getFirst();
        assertEquals("This reading is not proof that a customer", reading.idea());
        assertEquals(
                "This idea is only broad words, such as software or health. Those words are not a grade.",
                reading.paul().basis()
        );
    }

    @Test
    void theQuestionnairesOnDiskGradeTheCurrentAnswers() throws Exception {
        Path dir = Path.of("..", "questionaires");
        Map<String, String> questionnaires = Map.of(
                "Nick", Files.readString(dir.resolve("Nick_Questionnaire.md")),
                "Paul", Files.readString(dir.resolve("Paul_Questionnaire.md")),
                "Zach", Files.readString(dir.resolve("Zach_Questionnaire.md"))
        );

        IdeaGrade mushrooms = grade("Idea: a home mushroom grow kit", questionnaires).getFirst();
        IdeaGrade agents = grade("Idea: AI agents that carry out reviewable workflows", questionnaires).getFirst();

        assertTrue(questionnaires.get("Zach").contains("History, politics, news, philosophy, emerging technology"));
        assertEquals(IdeaGrader.INSUFFICIENT, mushrooms.zach().band());
        assertEquals(IdeaGrader.STRONG, mushrooms.paul().band());
        assertEquals(IdeaGrader.INSUFFICIENT, mushrooms.productMarketFit().band());
        assertEquals(IdeaGrader.INSUFFICIENT, mushrooms.market().band());
        assertTrue(mushrooms.market().basis().contains("not a market"));
        assertEquals(IdeaGrader.STRONG, agents.nick().band());
        assertTrue(agents.nick().citations().stream().anyMatch(citation -> citation.startsWith("Q1:") || citation.startsWith("Q21:")));
    }

    private static List<IdeaGrade> grade(String idea, Map<String, String> questionnaires) {
        return IdeaGrader.grade(idea, questionnaires);
    }

    private static String questionnaire(String body) {
        return """
                # FOUNDERS LAB

                ## STEP 1 — MAIN QUESTIONNAIRE

                %s
                """.formatted(body);
    }
}
