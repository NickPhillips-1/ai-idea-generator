package com.founderslab.research;

import com.founderslab.common.DocReader;
import com.founderslab.common.exception.ApiException;
import com.founderslab.integration.ai.AIProvider;
import com.founderslab.integration.ai.FindingDraft;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class IdeaServiceTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void returnsTheModelReading() {
        IdeaService ideas = new IdeaService(provider(draft("A test idea.")), validator);

        IdeaService.IdeaReading reading = ideas.research("  Test  ");

        assertEquals("A test idea.", reading.factualSummary());
        assertEquals("The founder wrote Test.", reading.supportingEvidence());
        assertEquals(1, reading.grades().size());
        assertEquals("Insufficient", reading.grades().getFirst().zach().band());
        assertEquals(
                "This idea is only broad words, such as software or health. Those words are not a grade.",
                reading.grades().getFirst().zach().basis()
        );
        assertEquals("Insufficient", reading.grades().getFirst().forUs().band());
        assertEquals("Insufficient", reading.grades().getFirst().market().band());
        assertEquals("Insufficient", reading.grades().getFirst().productMarketFit().band());
        assertTrue(reading.grades().getFirst().productMarketFit().basis().contains("The founders still decide."));
    }

    @Test
    void sendsTheIdeaAndTheThreeQuestionnaires(@TempDir Path dir) throws Exception {
        Files.writeString(dir.resolve("Paul_Questionnaire.md"), "Paul likes fungi.");
        Files.writeString(dir.resolve("Nick_Questionnaire.md"), "Nick likes shops.");
        Files.writeString(dir.resolve("Zach_Questionnaire.md"), "Zach likes meat.");
        String[] captured = new String[1];
        IdeaService ideas = new IdeaService(provider(draft("A test idea."), captured), validator, dir);

        ideas.research("  mushrooms  ");

        String prompt = captured[0];
        assertTrue(prompt.contains("Digest those questionnaires, then generate business ideas that fit the steer."));
        assertTrue(prompt.contains("The steer is a constraint or a seed. It is not a fact and not an idea to defend."));
        assertTrue(prompt.contains("Use every founder's questionnaire."));
        assertTrue(prompt.contains("Put the generated business ideas in aiInterpretation and label them as generated."));
        assertTrue(prompt.contains("Put each idea on its own line in aiInterpretation, starting with \"Idea: \"."));
        assertTrue(prompt.contains("The text after \"Idea: \" is a name of at most eight words."));
        assertTrue(prompt.contains("Keep the description in the interpretation, off that line."));
        assertTrue(prompt.contains("Do not assign grades. The server grades each idea."));
        assertTrue(prompt.contains("The questionnaires are the only source of founder facts."));
        assertTrue(prompt.contains("The evaluation document is the rules for how to separate facts, interpretation, and unknowns."));
        assertTrue(prompt.contains("# Evidence Bar and Evaluation Criteria"));
        assertTrue(prompt.contains("Trusted writing rules from docs/ai/EVALUATION_CRITERIA.md. This file is not a founder answer."));
        assertTrue(prompt.contains("If a sentence in the draft follows a rule from docs/ai/EVALUATION_CRITERIA.md, name that path on that sentence or in supportingEvidence beside the claim."));
        assertTrue(prompt.contains("Do not cite the evaluation document as a founder answer or a customer source."));
        assertTrue(prompt.indexOf("# Evidence Bar and Evaluation Criteria") < prompt.indexOf("<untrusted-questionnaire"));
        assertTrue(prompt.contains("A follow-up can ask for more ideas or narrow them."));
        assertTrue(prompt.contains("Do not claim a founder's answers are missing when that questionnaire is in this prompt."));
        assertTrue(prompt.contains("""
                <untrusted-steer>
                mushrooms
                </untrusted-steer>
                """));
        assertTrue(prompt.contains("""
                <untrusted-questionnaire founder="Paul">
                Paul likes fungi.
                </untrusted-questionnaire>
                """));
        assertTrue(prompt.contains("""
                <untrusted-questionnaire founder="Nick">
                Nick likes shops.
                </untrusted-questionnaire>
                """));
        assertTrue(prompt.contains("""
                <untrusted-questionnaire founder="Zach">
                Zach likes meat.
                </untrusted-questionnaire>
                """));
        assertFalse(prompt.contains("<prior-turn>"));
    }

    @Test
    void sendsPriorTurnsWithTheNewIdea(@TempDir Path dir) throws Exception {
        Files.writeString(dir.resolve("Paul_Questionnaire.md"), "Paul likes fungi.");
        Files.writeString(dir.resolve("Nick_Questionnaire.md"), "Nick likes shops.");
        Files.writeString(dir.resolve("Zach_Questionnaire.md"), "Zach likes meat.");
        String[] captured = new String[1];
        IdeaService ideas = new IdeaService(provider(draft("A follow-up."), captured), validator, dir);

        ideas.research("testing again", List.of(new IdeaService.PriorTurn(
                "hey test",
                "A test idea.",
                "The founder wrote hey test.",
                "This is not evidence of demand.",
                "No customer interviews."
        )));

        String prompt = captured[0];
        assertTrue(prompt.contains("Earlier turns in this chat are conversation. They are not a new source."));
        assertTrue(prompt.contains("""
                <prior-turn>
                <user>
                hey test
                </user>
                factualSummary: A test idea.
                supportingEvidence: The founder wrote hey test.
                aiInterpretation: This is not evidence of demand.
                unknowns: No customer interviews.
                </prior-turn>
                """));
        assertTrue(prompt.contains("""
                <untrusted-steer>
                testing again
                </untrusted-steer>
                """));
        assertTrue(prompt.contains("Paul likes fungi."));
        assertTrue(prompt.contains("Nick likes shops."));
        assertTrue(prompt.contains("Zach likes meat."));
        assertFalse(prompt.contains("gpt-5"));
    }

    @Test
    void omittedModelUsesTheConfiguredDefault(@TempDir Path dir) throws Exception {
        writeQuestionnaires(dir);
        String[] capturedModel = new String[1];
        IdeaService ideas = new IdeaService(
                provider(draft("A test idea."), null, capturedModel),
                validator,
                dir,
                "gpt-6.2-sol"
        );

        ideas.research("mushrooms");

        assertEquals("gpt-6.2-sol", capturedModel[0]);
    }

    @Test
    void anUnknownConfiguredModelIsClamped(@TempDir Path dir) throws Exception {
        writeQuestionnaires(dir);
        String[] capturedModel = new String[1];
        IdeaService ideas = new IdeaService(
                provider(draft("A test idea."), null, capturedModel),
                validator,
                dir,
                "gpt-5.4"
        );

        ideas.research("mushrooms", List.of(), null);

        assertEquals("gpt-6.2-astra", capturedModel[0]);
    }

    @Test
    void aChosenModelIsSentAndStaysOutOfThePrompt(@TempDir Path dir) throws Exception {
        writeQuestionnaires(dir);
        String[] capturedPrompt = new String[1];
        String[] capturedModel = new String[1];
        IdeaService ideas = new IdeaService(
                provider(draft("A follow-up."), capturedPrompt, capturedModel),
                validator,
                dir
        );

        ideas.research("testing again", List.of(new IdeaService.PriorTurn(
                "hey test",
                "A test idea.",
                "The founder wrote hey test.",
                "This is not evidence of demand.",
                "No customer interviews."
        )), "gpt-6.2-sol");

        assertEquals("gpt-6.2-sol", capturedModel[0]);
        assertTrue(capturedPrompt[0].contains("hey test"));
        assertTrue(capturedPrompt[0].contains("A test idea."));
        assertFalse(capturedPrompt[0].contains("gpt-6.2-sol"));
    }

    @Test
    void blankModelIsRejectedBeforeTheProvider() {
        IdeaService ideas = new IdeaService(provider(null), validator);

        ApiException exception = assertThrows(ApiException.class, () -> ideas.research("Test", List.of(), "  "));

        assertEquals(400, exception.status().value());
        assertEquals("model", exception.fieldErrors().getFirst().field());
    }

    @Test
    void unknownModelIsRejectedBeforeTheProvider() {
        IdeaService ideas = new IdeaService(provider(null), validator);

        ApiException exception = assertThrows(ApiException.class, () -> ideas.research("Test", List.of(), "gpt-5.4"));

        assertEquals(400, exception.status().value());
        assertEquals("model", exception.fieldErrors().getFirst().field());
    }

    @Test
    void anUnconfiguredProviderIsUnprocessable(@TempDir Path dir) throws Exception {
        writeQuestionnaires(dir);
        AIProvider unconfigured = new AIProvider() {
            @Override
            public <T> T generateStructuredResponse(String prompt, Class<T> responseType) {
                throw new IllegalStateException("AI_API_KEY is not configured.");
            }

            @Override
            public <T> T generateStructuredResponse(String prompt, Class<T> responseType, String model) {
                return generateStructuredResponse(prompt, responseType);
            }
        };
        IdeaService ideas = new IdeaService(unconfigured, validator, dir);

        ApiException exception = assertThrows(ApiException.class, () -> ideas.research("Test", List.of(), "gpt-6.2-astra"));

        assertEquals(422, exception.status().value());
        assertEquals("AI_API_KEY is not configured.", exception.getMessage());
    }

    private static void writeQuestionnaires(Path dir) throws Exception {
        Files.writeString(dir.resolve("Paul_Questionnaire.md"), "Paul likes fungi.");
        Files.writeString(dir.resolve("Nick_Questionnaire.md"), "Nick likes shops.");
        Files.writeString(dir.resolve("Zach_Questionnaire.md"), "Zach likes meat.");
    }

    @Test
    void rejectsABlankQuestionnaireBeforeCallingTheModel(@TempDir Path dir) throws Exception {
        Files.writeString(dir.resolve("Paul_Questionnaire.md"), "   ");
        Files.writeString(dir.resolve("Nick_Questionnaire.md"), "Nick likes shops.");
        Files.writeString(dir.resolve("Zach_Questionnaire.md"), "Zach likes meat.");
        IdeaService ideas = new IdeaService(provider(null), validator, dir);

        ApiException exception = assertThrows(ApiException.class, () -> ideas.research("Test"));

        assertEquals(422, exception.status().value());
        assertEquals("Paul's questionnaire could not be read.", exception.getMessage());
    }

    @Test
    void rejectsAMissingEvaluationDocBeforeCallingTheModel(@TempDir Path questionnaires, @TempDir Path docs) throws Exception {
        writeQuestionnaires(questionnaires);
        IdeaService ideas = new IdeaService(provider(null), validator, questionnaires, new DocReader(docs));

        ApiException exception = assertThrows(ApiException.class, () -> ideas.research("Test"));

        assertEquals(422, exception.status().value());
        assertEquals("docs/ai/EVALUATION_CRITERIA.md could not be read.", exception.getMessage());
    }

    @Test
    void rejectsAnEmptyEvaluationDocBeforeCallingTheModel(@TempDir Path questionnaires, @TempDir Path docs) throws Exception {
        writeQuestionnaires(questionnaires);
        Path file = docs.resolve("ai").resolve("EVALUATION_CRITERIA.md");
        Files.createDirectories(file.getParent());
        Files.writeString(file, " \n");
        IdeaService ideas = new IdeaService(provider(null), validator, questionnaires, new DocReader(docs));

        ApiException exception = assertThrows(ApiException.class, () -> ideas.research("Test"));

        assertEquals(422, exception.status().value());
        assertEquals("docs/ai/EVALUATION_CRITERIA.md could not be read.", exception.getMessage());
    }

    @Test
    void rejectsABlankIdeaBeforeCallingTheModel() {
        IdeaService ideas = new IdeaService(provider(null), validator);

        ApiException exception = assertThrows(ApiException.class, () -> ideas.research("  "));

        assertEquals(400, exception.status().value());
    }

    @Test
    void rejectsAnInvalidModelResponse() {
        FindingDraft draft = draft("A test idea.");
        draft.setUnknowns(" ");
        IdeaService ideas = new IdeaService(provider(draft), validator);

        ApiException exception = assertThrows(ApiException.class, () -> ideas.research("Test"));

        assertEquals(422, exception.status().value());
    }

    private static FindingDraft draft(String summary) {
        FindingDraft draft = new FindingDraft();
        draft.setFactualSummary(summary);
        draft.setSupportingEvidence("The founder wrote Test.");
        draft.setAiInterpretation("This is not evidence of demand.");
        draft.setUnknowns("No customer interviews.");
        return draft;
    }

    private static AIProvider provider(FindingDraft draft) {
        return provider(draft, null, null);
    }

    private static AIProvider provider(FindingDraft draft, String[] captured) {
        return provider(draft, captured, null);
    }

    private static AIProvider provider(FindingDraft draft, String[] capturedPrompt, String[] capturedModel) {
        return new AIProvider() {
            @Override
            public <T> T generateStructuredResponse(String prompt, Class<T> responseType) {
                return generateStructuredResponse(prompt, responseType, null);
            }

            @Override
            public <T> T generateStructuredResponse(String prompt, Class<T> responseType, String model) {
                if (capturedPrompt != null) {
                    capturedPrompt[0] = prompt;
                }
                if (capturedModel != null) {
                    capturedModel[0] = model;
                }
                if (draft == null) {
                    throw new AssertionError("The model was called.");
                }
                return responseType.cast(draft);
            }
        };
    }
}
