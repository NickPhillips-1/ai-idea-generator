package com.founderslab.research;

public record IdeaGrade(
        String idea,
        FounderGrade nick,
        FounderGrade paul,
        FounderGrade zach,
        FounderGrade productMarketFit,
        FounderGrade forUs,
        FounderGrade market
) {
}
