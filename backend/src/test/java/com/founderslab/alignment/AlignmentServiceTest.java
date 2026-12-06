package com.founderslab.alignment;

import com.founderslab.common.DocReader;
import com.founderslab.common.exception.ApiException;
import com.founderslab.founder.CurrentFounder;
import com.founderslab.founder.WorkspaceMember;
import com.founderslab.founder.WorkspaceMemberId;
import com.founderslab.founder.WorkspaceMemberRepository;
import com.founderslab.integration.ai.AIProvider;
import com.founderslab.integration.ai.FindingDraft;
import com.founderslab.questionnaire.Questionnaire;
import com.founderslab.questionnaire.QuestionnaireRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.jdbc.core.JdbcTemplate;

import java.lang.reflect.Field;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AlignmentServiceTest {

    @Test
    void promptIncludesTheAlignmentRulesAndTheAnswers() throws Exception {
        UUID idA = UUID.randomUUID();
        UUID idB = UUID.randomUUID();
        String answersA = "{\"interests\":\"fungi\"}";
        String answersB = "{\"interests\":\"shops\"}";
        String[] captured = new String[1];
        AlignmentService alignments = service(
                idA,
                idB,
                answersA,
                answersB,
                new DocReader(Path.of("../docs")),
                captured
        );

        alignments.generate(List.of(idA, idB));

        String prompt = captured[0];
        assertTrue(prompt.contains("# Founders Lab — Paul Step 2: AI Alignment Finder"));
        assertTrue(prompt.contains("Trusted writing rules from docs/ai/Paul_Step_2_Alignment_Finder.md. This file is not a founder answer."));
        assertTrue(prompt.contains("If aiInterpretation applies a rule from docs/ai/Paul_Step_2_Alignment_Finder.md, cite that path there."));
        assertTrue(prompt.contains("<untrusted-questionnaire id=\"" + idA + "\">\n" + answersA + "\n</untrusted-questionnaire>"));
        assertTrue(prompt.contains("<untrusted-questionnaire id=\"" + idB + "\">\n" + answersB + "\n</untrusted-questionnaire>"));
        assertFalse(prompt.contains("Questionnaire@"));
    }

    @Test
    void missingAlignmentDocFailsBeforeTheModel(@TempDir Path docs) throws Exception {
        UUID idA = UUID.randomUUID();
        UUID idB = UUID.randomUUID();
        String[] captured = new String[1];
        AlignmentService alignments = service(
                idA,
                idB,
                "{\"interests\":\"fungi\"}",
                "{\"interests\":\"shops\"}",
                new DocReader(docs),
                captured
        );

        ApiException exception = assertThrows(
                ApiException.class,
                () -> alignments.generate(List.of(idA, idB))
        );

        assertEquals(422, exception.status().value());
        assertEquals("docs/ai/Paul_Step_2_Alignment_Finder.md could not be read.", exception.getMessage());
        assertNull(captured[0]);
    }

    private static AlignmentService service(
            UUID idA,
            UUID idB,
            String answersA,
            String answersB,
            DocReader docs,
            String[] captured
    ) throws Exception {
        UUID workspaceId = UUID.randomUUID();
        UUID founderA = UUID.randomUUID();
        UUID founderB = UUID.randomUUID();
        Questionnaire first = questionnaire(idA, founderA, answersA);
        Questionnaire second = questionnaire(idB, founderB, answersB);
        QuestionnaireRepository questionnaires = mock(QuestionnaireRepository.class);
        when(questionnaires.findById(idA)).thenReturn(Optional.of(first));
        when(questionnaires.findById(idB)).thenReturn(Optional.of(second));
        FounderAlignmentRepository alignments = mock(FounderAlignmentRepository.class);
        when(alignments.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));
        CurrentFounder currentFounder = mock(CurrentFounder.class);
        when(currentFounder.requireMembership()).thenReturn(member(workspaceId, founderA));
        WorkspaceMemberRepository members = mock(WorkspaceMemberRepository.class);
        when(members.findFirstByIdFounderId(founderA)).thenReturn(Optional.of(member(workspaceId, founderA)));
        when(members.findFirstByIdFounderId(founderB)).thenReturn(Optional.of(member(workspaceId, founderB)));
        return new AlignmentService(
                questionnaires,
                alignments,
                currentFounder,
                members,
                provider(captured),
                new JdbcTemplate() {
                    @Override
                    public int update(String sql, Object... args) {
                        return 1;
                    }
                },
                docs
        );
    }

    private static WorkspaceMember member(UUID workspaceId, UUID founderId) {
        return new WorkspaceMember(new WorkspaceMemberId(workspaceId, founderId));
    }

    private static Questionnaire questionnaire(UUID id, UUID founderId, String answers) throws Exception {
        Questionnaire row = new Questionnaire(founderId, UUID.randomUUID(), answers);
        Field field = Questionnaire.class.getDeclaredField("id");
        field.setAccessible(true);
        field.set(row, id);
        return row;
    }

    private static AIProvider provider(String[] captured) {
        return new AIProvider() {
            @Override
            public <T> T generateStructuredResponse(String prompt, Class<T> responseType) {
                captured[0] = prompt;
                FindingDraft draft = new FindingDraft();
                draft.setFactualSummary("Overlap is an interpretation.");
                draft.setSupportingEvidence("The answers name fungi and shops.");
                draft.setAiInterpretation("A complementary connection is an interpretation until the founders confirm it.");
                draft.setUnknowns("No founder has confirmed the connection.");
                return responseType.cast(draft);
            }

            @Override
            public <T> T generateStructuredResponse(String prompt, Class<T> responseType, String model) {
                return generateStructuredResponse(prompt, responseType);
            }
        };
    }
}
