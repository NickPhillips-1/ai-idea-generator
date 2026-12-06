package com.founderslab;

import com.founderslab.founder.Founder;
import com.founderslab.founder.FounderRepository;
import com.founderslab.founder.WorkspaceMember;
import com.founderslab.founder.WorkspaceMemberId;
import com.founderslab.founder.WorkspaceMemberRepository;
import com.founderslab.integration.ai.AIProvider;
import com.founderslab.integration.ai.FindingDraft;
import com.founderslab.integration.sources.ResearchData;
import com.founderslab.integration.sources.ResearchRequest;
import com.founderslab.integration.sources.ResearchSourceAdapter;
import com.founderslab.jobs.ResearchWorker;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "founderslab.research.scheduler=false",
        "founderslab.research.max-jobs-per-hour=1"
})
@AutoConfigureMockMvc
@Testcontainers
@Import(ResearchPathTest.Fixtures.class)
class ResearchPathTest {

    private static final UUID WORKSPACE_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID SOURCE_ID = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final UUID TEMPLATE_ID = UUID.fromString("00000000-0000-0000-0000-000000000003");

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:17-alpine");

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("COOKIE_SECURE", () -> "false");
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private FounderRepository founders;

    @Autowired
    private WorkspaceMemberRepository members;

    @Autowired
    private ResearchWorker worker;

    @Autowired
    private Fixtures.CountingAdapter adapter;

    @Autowired
    private Fixtures.RecordingAi ai;

    @Test
    void questionnaireAlignmentDirectionAndFindingStayCited() throws Exception {
        founders.save(new Founder("Ada", "ada@example.com"));
        Founder grace = founders.save(new Founder("Grace", "grace@example.com"));
        members.save(new WorkspaceMember(new WorkspaceMemberId(WORKSPACE_ID, founders.findByEmailIgnoreCase("ada@example.com").orElseThrow().getId())));
        members.save(new WorkspaceMember(new WorkspaceMemberId(WORKSPACE_ID, grace.getId())));

        String adaQuestionnaire = submit("ada@example.com");
        String graceQuestionnaire = submit("grace@example.com");
        int promptsAtAlignment = ai.prompts.size();

        String alignmentId = mockMvc.perform(post("/api/v1/alignments/generate")
                        .with(founder("ada@example.com"))
                        .with(csrf())
                        .contentType("application/json")
                        .content("{\"questionnaireIds\":[\"" + adaQuestionnaire + "\",\"" + graceQuestionnaire + "\"]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("READY"))
                .andReturn().getResponse().getContentAsString();
        alignmentId = alignmentId.replaceAll(".*\"id\":\"([^\"]+)\".*", "$1");
        String alignmentPrompt = ai.prompts.get(promptsAtAlignment);
        org.junit.jupiter.api.Assertions.assertTrue(alignmentPrompt.contains("# Founders Lab — Paul Step 2: AI Alignment Finder"));
        org.junit.jupiter.api.Assertions.assertTrue(alignmentPrompt.contains("Trusted writing rules from docs/ai/Paul_Step_2_Alignment_Finder.md. This file is not a founder answer."));
        org.junit.jupiter.api.Assertions.assertTrue(alignmentPrompt.contains("If aiInterpretation applies a rule from docs/ai/Paul_Step_2_Alignment_Finder.md, cite that path there."));
        org.junit.jupiter.api.Assertions.assertTrue(alignmentPrompt.contains("retail fixtures"));
        org.junit.jupiter.api.Assertions.assertTrue(alignmentPrompt.contains("<untrusted-questionnaire id=\"" + adaQuestionnaire + "\">"));
        org.junit.jupiter.api.Assertions.assertTrue(alignmentPrompt.contains("<untrusted-questionnaire id=\"" + graceQuestionnaire + "\">"));
        org.junit.jupiter.api.Assertions.assertFalse(alignmentPrompt.contains("Questionnaire@"));

        String directionId = mockMvc.perform(post("/api/v1/directions")
                        .with(founder("ada@example.com"))
                        .with(csrf())
                        .contentType("application/json")
                        .content("{\"alignmentId\":\"" + alignmentId + "\",\"title\":\"Shop fixtures\",\"description\":\"Physical fixtures for small retailers\",\"origin\":\"FOUNDER\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        directionId = directionId.replaceAll(".*\"id\":\"([^\"]+)\".*", "$1");

        mockMvc.perform(post("/api/v1/directions/" + directionId + "/research")
                        .with(founder("ada@example.com"))
                        .with(csrf())
                        .header("Idempotency-Key", "path-1")
                        .contentType("application/json")
                        .content("{\"approvedResearchSourceId\":\"" + SOURCE_ID + "\"}"))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.status").value("PENDING"));

        int promptsBeforeCensus = ai.prompts.size();
        worker.execute(worker.claim());
        String censusPrompt = ai.prompts.get(promptsBeforeCensus);
        org.junit.jupiter.api.Assertions.assertTrue(censusPrompt.contains("# Evidence Bar and Evaluation Criteria"));
        org.junit.jupiter.api.Assertions.assertTrue(censusPrompt.contains("# Research pipeline"));
        org.junit.jupiter.api.Assertions.assertTrue(censusPrompt.contains("Trusted writing rules from docs/ai/EVALUATION_CRITERIA.md. This file is not a founder answer."));
        org.junit.jupiter.api.Assertions.assertTrue(censusPrompt.contains("Trusted writing rules from docs/ai/RESEARCH_PIPELINE.md. This file is not a founder answer."));
        org.junit.jupiter.api.Assertions.assertTrue(censusPrompt.contains("If the draft applies a rule from docs/ai/EVALUATION_CRITERIA.md or docs/ai/RESEARCH_PIPELINE.md, cite that path beside the claim."));
        org.junit.jupiter.api.Assertions.assertTrue(censusPrompt.contains("Census payload numbers are cited from the payload, not from the docs."));
        org.junit.jupiter.api.Assertions.assertTrue(censusPrompt.contains("[[\"NAME\",\"ESTAB\"],[\"California\",\"100\"]]"));
        org.junit.jupiter.api.Assertions.assertTrue(censusPrompt.contains("Summarize only this Census payload. Do not invent sources."));

        String findings = mockMvc.perform(get("/api/v1/directions/" + directionId + "/findings").with(founder("ada@example.com")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].verificationStatus").value("UNREVIEWED"))
                .andExpect(jsonPath("$.items[0].factualSummary").value("County Business Patterns lists 100 establishments."))
                .andExpect(jsonPath("$.items[0].aiInterpretation").value("This reading is not proof that a customer has the problem."))
                .andExpect(jsonPath("$.items[0].unknowns").value(org.hamcrest.Matchers.containsString("cannot support willingness to pay")))
                .andExpect(jsonPath("$.items[0].researchSourceId").isNotEmpty())
                .andReturn().getResponse().getContentAsString();
        String findingId = com.jayway.jsonpath.JsonPath.read(findings, "$.items[0].id");
        String jobId = com.jayway.jsonpath.JsonPath.read(
                mockMvc.perform(get("/api/v1/directions/" + directionId + "/findings").with(founder("ada@example.com")))
                        .andReturn().getResponse().getContentAsString(),
                "$.items[0].id"
        );
        org.junit.jupiter.api.Assertions.assertEquals(findingId, jobId);

        mockMvc.perform(get("/api/v1/research-jobs/" + java.util.UUID.randomUUID()).with(founder("stranger@example.com")))
                .andExpect(status().isForbidden());

        String opportunityId = com.jayway.jsonpath.JsonPath.read(mockMvc.perform(post("/api/v1/opportunities")
                        .with(founder("ada@example.com"))
                        .with(csrf())
                        .contentType("application/json")
                        .content("{\"title\":\"Shop fixtures\",\"customerProblem\":\"Retailers need a sturdier fixture\",\"targetCustomer\":\"Independent hardware stores\",\"findingIds\":[\"" + findingId + "\"]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.businessType").value("PHYSICAL_PRODUCT"))
                .andExpect(jsonPath("$.evaluationSummary").value(""))
                .andReturn().getResponse().getContentAsString(), "$.id");

        mockMvc.perform(post("/api/v1/opportunities/" + opportunityId + "/products")
                        .with(founder("ada@example.com"))
                        .with(csrf())
                        .contentType("application/json")
                        .content("{\"description\":\"A steel shelf bracket\",\"targetBuyers\":\"Hardware stores\",\"differentiation\":\"Heavier gauge than the common import\",\"estimatedCosts\":\"Shop time and steel, not a verified unit cost\",\"feasibility\":\"A small shop can cut and weld it. This is a note, not a verified study.\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.businessType").value("PHYSICAL_PRODUCT"));

        mockMvc.perform(post("/api/v1/opportunities/" + opportunityId + "/decisions")
                        .with(founder("ada@example.com"))
                        .with(csrf())
                        .contentType("application/json")
                        .content("{\"decision\":\"ADVANCE\",\"rationale\":\"The Census count is only market structure. Customer pain is still unknown.\"}"))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/api/v1/opportunities/" + opportunityId + "/decisions")
                        .with(founder("grace@example.com"))
                        .with(csrf())
                        .contentType("application/json")
                        .content("{\"decision\":\"INVESTIGATE\",\"rationale\":\"We still need a source that describes the buyer.\"}"))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/v1/opportunities/" + opportunityId).with(founder("ada@example.com")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DRAFT"));
        mockMvc.perform(get("/api/v1/opportunities/" + opportunityId + "/decisions").with(founder("ada@example.com")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(2))
                .andExpect(jsonPath("$.items[0].decision").value("ADVANCE"))
                .andExpect(jsonPath("$.items[1].decision").value("INVESTIGATE"));

        mockMvc.perform(post("/api/v1/directions/" + directionId + "/research")
                        .with(founder("ada@example.com"))
                        .with(csrf())
                        .header("Idempotency-Key", "path-1")
                        .contentType("application/json")
                        .content("{\"approvedResearchSourceId\":\"" + SOURCE_ID + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUCCEEDED"));

        mockMvc.perform(post("/api/v1/directions/" + directionId + "/research")
                        .with(founder("ada@example.com"))
                        .with(csrf())
                        .header("Idempotency-Key", "path-2")
                        .contentType("application/json")
                        .content("{\"approvedResearchSourceId\":\"" + SOURCE_ID + "\"}"))
                .andExpect(status().isTooManyRequests());

        org.junit.jupiter.api.Assertions.assertEquals(1, adapter.calls());
    }

    @Test
    void savedIdeaIsListedForTheFounderWhoSentIt() throws Exception {
        Founder ada = founders.save(new Founder("Ada Ideas", "idea-ada@example.com"));
        Founder grace = founders.save(new Founder("Grace Ideas", "idea-grace@example.com"));
        members.save(new WorkspaceMember(new WorkspaceMemberId(WORKSPACE_ID, ada.getId())));
        members.save(new WorkspaceMember(new WorkspaceMemberId(WORKSPACE_ID, grace.getId())));

        String first = mockMvc.perform(post("/api/v1/ideas")
                        .with(founder("idea-ada@example.com"))
                        .with(csrf())
                        .contentType("application/json")
                        .content("{\"prompt\":\"  Shop fixtures  \"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.prompt").value("Shop fixtures"))
                .andExpect(jsonPath("$.turns[0].prompt").value("Shop fixtures"))
                .andExpect(jsonPath("$.turns[0].factualSummary").value("County Business Patterns lists 100 establishments."))
                .andExpect(jsonPath("$.turns[0].supportingEvidence").value("ESTAB 100"))
                .andExpect(jsonPath("$.turns[0].aiInterpretation").value("This reading is not proof that a customer has the problem."))
                .andExpect(jsonPath("$.turns[0].unknowns").value("County Business Patterns does not show willingness to pay or a customer problem."))
                .andExpect(jsonPath("$.turns[0].model").value("gpt-6.2-astra"))
                .andExpect(jsonPath("$.turns[0].grades[0].nick.band").value("Insufficient"))
                .andExpect(jsonPath("$.turns[0].grades[0].paul.band").value("Insufficient"))
                .andExpect(jsonPath("$.turns[0].grades[0].zach.band").value("Insufficient"))
                .andExpect(jsonPath("$.turns[0].grades[0].zach.basis").value("This idea is only broad words, such as software or health. Those words are not a grade."))
                .andExpect(jsonPath("$.turns[0].grades[0].forUs.band").value("Insufficient"))
                .andExpect(jsonPath("$.turns[0].grades[0].market.band").value("Insufficient"))
                .andExpect(jsonPath("$.turns[0].grades[0].market.basis").value(org.hamcrest.Matchers.containsString("not a market")))
                .andExpect(jsonPath("$.turns[0].grades[0].productMarketFit.band").value("Insufficient"))
                .andExpect(jsonPath("$.turns[0].grades[0].productMarketFit.basis").value(org.hamcrest.Matchers.containsString("The founders still decide.")))
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.createdAt").isNotEmpty())
                .andReturn().getResponse().getContentAsString();
        String firstId = com.jayway.jsonpath.JsonPath.read(first, "$.id");

        String second = mockMvc.perform(post("/api/v1/ideas")
                        .with(founder("idea-ada@example.com"))
                        .with(csrf())
                        .contentType("application/json")
                        .content("{\"prompt\":\"mushrooms\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.prompt").value("mushrooms"))
                .andReturn().getResponse().getContentAsString();
        String secondId = com.jayway.jsonpath.JsonPath.read(second, "$.id");

        mockMvc.perform(get("/api/v1/ideas").with(founder("idea-ada@example.com")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(2))
                .andExpect(jsonPath("$.limit").value(2))
                .andExpect(jsonPath("$.offset").value(0))
                .andExpect(jsonPath("$.items[0].id").value(secondId))
                .andExpect(jsonPath("$.items[0].prompt").value("mushrooms"))
                .andExpect(jsonPath("$.items[0].createdAt").isNotEmpty())
                .andExpect(jsonPath("$.items[0].factualSummary").doesNotExist())
                .andExpect(jsonPath("$.items[0].turns").doesNotExist())
                .andExpect(jsonPath("$.items[1].id").value(firstId))
                .andExpect(jsonPath("$.items[1].prompt").value("Shop fixtures"));

        mockMvc.perform(get("/api/v1/ideas/" + secondId).with(founder("idea-ada@example.com")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(secondId))
                .andExpect(jsonPath("$.prompt").value("mushrooms"))
                .andExpect(jsonPath("$.turns[0].factualSummary").value("County Business Patterns lists 100 establishments."));

        mockMvc.perform(get("/api/v1/ideas").with(founder("idea-grace@example.com")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(0))
                .andExpect(jsonPath("$.items").isEmpty());

        mockMvc.perform(get("/api/v1/ideas/" + secondId).with(founder("idea-grace@example.com")))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/v1/ideas/" + UUID.randomUUID()).with(founder("idea-ada@example.com")))
                .andExpect(status().isNotFound());
    }

    @Test
    void followUpStaysOnTheSameChat() throws Exception {
        Founder ada = founders.save(new Founder("Ada Follow", "idea-follow-ada@example.com"));
        Founder grace = founders.save(new Founder("Grace Follow", "idea-follow-grace@example.com"));
        members.save(new WorkspaceMember(new WorkspaceMemberId(WORKSPACE_ID, ada.getId())));
        members.save(new WorkspaceMember(new WorkspaceMemberId(WORKSPACE_ID, grace.getId())));

        String first = mockMvc.perform(post("/api/v1/ideas")
                        .with(founder("idea-follow-ada@example.com"))
                        .with(csrf())
                        .contentType("application/json")
                        .content("{\"prompt\":\"hey test\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.turns.length()").value(1))
                .andReturn().getResponse().getContentAsString();
        String id = com.jayway.jsonpath.JsonPath.read(first, "$.id");

        mockMvc.perform(post("/api/v1/ideas/" + id + "/turns")
                        .with(founder("idea-follow-ada@example.com"))
                        .with(csrf())
                        .contentType("application/json")
                        .content("{\"prompt\":\"testing again\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.prompt").value("hey test"))
                .andExpect(jsonPath("$.turns.length()").value(2))
                .andExpect(jsonPath("$.turns[0].prompt").value("hey test"))
                .andExpect(jsonPath("$.turns[1].prompt").value("testing again"))
                .andExpect(jsonPath("$.turns[1].factualSummary").value("County Business Patterns lists 100 establishments."))
                .andExpect(jsonPath("$.turns[0].model").value("gpt-6.2-astra"))
                .andExpect(jsonPath("$.turns[1].model").value("gpt-6.2-astra"));

        mockMvc.perform(get("/api/v1/ideas").with(founder("idea-follow-ada@example.com")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.items[0].id").value(id))
                .andExpect(jsonPath("$.items[0].prompt").value("hey test"));

        mockMvc.perform(post("/api/v1/ideas/" + id + "/turns")
                        .with(founder("idea-follow-grace@example.com"))
                        .with(csrf())
                        .contentType("application/json")
                        .content("{\"prompt\":\"nope\"}"))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/v1/ideas/" + id).with(founder("idea-follow-ada@example.com")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.turns.length()").value(2));

        mockMvc.perform(post("/api/v1/ideas")
                        .with(founder("idea-follow-ada@example.com"))
                        .with(csrf())
                        .contentType("application/json")
                        .content("{\"prompt\":\"missing model\",\"model\":\" \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("model"));

        mockMvc.perform(post("/api/v1/ideas/" + UUID.randomUUID() + "/turns")
                        .with(founder("idea-follow-ada@example.com"))
                        .with(csrf())
                        .contentType("application/json")
                        .content("{\"prompt\":\"missing\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void founderDeletesTheirOwnChat() throws Exception {
        Founder ada = founders.save(new Founder("Ada Delete", "idea-delete-ada@example.com"));
        Founder grace = founders.save(new Founder("Grace Delete", "idea-delete-grace@example.com"));
        members.save(new WorkspaceMember(new WorkspaceMemberId(WORKSPACE_ID, ada.getId())));
        members.save(new WorkspaceMember(new WorkspaceMemberId(WORKSPACE_ID, grace.getId())));

        String body = mockMvc.perform(post("/api/v1/ideas")
                        .with(founder("idea-delete-ada@example.com"))
                        .with(csrf())
                        .contentType("application/json")
                        .content("{\"prompt\":\"mushrooms\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String id = com.jayway.jsonpath.JsonPath.read(body, "$.id");

        mockMvc.perform(delete("/api/v1/ideas/" + id)
                        .with(founder("idea-delete-grace@example.com"))
                        .with(csrf()))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/v1/ideas/" + id).with(founder("idea-delete-ada@example.com")))
                .andExpect(status().isOk());

        mockMvc.perform(delete("/api/v1/ideas/" + id)
                        .with(founder("idea-delete-ada@example.com"))
                        .with(csrf()))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/ideas").with(founder("idea-delete-ada@example.com")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(0))
                .andExpect(jsonPath("$.items").isEmpty());

        mockMvc.perform(get("/api/v1/ideas/" + id).with(founder("idea-delete-ada@example.com")))
                .andExpect(status().isNotFound());

        mockMvc.perform(delete("/api/v1/ideas/" + id)
                        .with(founder("idea-delete-ada@example.com"))
                        .with(csrf()))
                .andExpect(status().isNotFound());

        mockMvc.perform(delete("/api/v1/ideas/" + UUID.randomUUID())
                        .with(founder("idea-delete-ada@example.com"))
                        .with(csrf()))
                .andExpect(status().isNotFound());
    }

    @Test
    void aFollowUpCanUseAnotherAllowlistedModel() throws Exception {
        Founder ada = founders.save(new Founder("Ada Models", "idea-model-ada@example.com"));
        members.save(new WorkspaceMember(new WorkspaceMemberId(WORKSPACE_ID, ada.getId())));
        int start = ai.prompts.size();

        String first = mockMvc.perform(post("/api/v1/ideas")
                        .with(founder("idea-model-ada@example.com"))
                        .with(csrf())
                        .contentType("application/json")
                        .content("{\"prompt\":\"hey test\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.turns[0].model").value("gpt-6.2-astra"))
                .andReturn().getResponse().getContentAsString();
        String id = com.jayway.jsonpath.JsonPath.read(first, "$.id");

        mockMvc.perform(post("/api/v1/ideas/" + id + "/turns")
                        .with(founder("idea-model-ada@example.com"))
                        .with(csrf())
                        .contentType("application/json")
                        .content("{\"prompt\":\"testing again\",\"model\":\"gpt-6.2-sol\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.turns.length()").value(2))
                .andExpect(jsonPath("$.turns[0].model").value("gpt-6.2-astra"))
                .andExpect(jsonPath("$.turns[1].model").value("gpt-6.2-sol"));

        mockMvc.perform(get("/api/v1/ideas/" + id).with(founder("idea-model-ada@example.com")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.turns[0].model").value("gpt-6.2-astra"))
                .andExpect(jsonPath("$.turns[1].model").value("gpt-6.2-sol"));

        org.junit.jupiter.api.Assertions.assertEquals("gpt-6.2-astra", ai.models.get(start));
        org.junit.jupiter.api.Assertions.assertEquals("gpt-6.2-sol", ai.models.get(start + 1));
        String followUp = ai.prompts.get(start + 1);
        org.junit.jupiter.api.Assertions.assertTrue(followUp.contains("hey test"));
        org.junit.jupiter.api.Assertions.assertTrue(followUp.contains("<prior-turn>"));
        org.junit.jupiter.api.Assertions.assertFalse(followUp.contains("gpt-6.2-sol"));

        mockMvc.perform(post("/api/v1/ideas/" + id + "/turns")
                        .with(founder("idea-model-ada@example.com"))
                        .with(csrf())
                        .contentType("application/json")
                        .content("{\"prompt\":\"nope\",\"model\":\"gpt-5.4\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("model"));
    }

    private String submit(String email) throws Exception {
        String body = mockMvc.perform(post("/api/v1/questionnaires")
                        .with(founder(email))
                        .with(csrf())
                        .contentType("application/json")
                        .content("{\"templateId\":\"" + TEMPLATE_ID + "\",\"answers\":{\"interests\":\"retail fixtures\",\"skills\":\"fabrication\",\"resources\":\"a small shop\",\"goals\":\"a physical product we can make\"}}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return body.replaceAll(".*\"id\":\"([^\"]+)\".*", "$1");
    }

    private static org.springframework.test.web.servlet.request.RequestPostProcessor founder(String email) {
        return user(email);
    }

    @TestConfiguration
    static class Fixtures {
        @Bean
        @Primary
        CountingAdapter countingAdapter() {
            return new CountingAdapter();
        }

        @Bean
        @Primary
        RecordingAi fixtureAi() {
            return new RecordingAi();
        }

        static class RecordingAi implements AIProvider {
            private final List<String> prompts = new ArrayList<>();
            private final List<String> models = new ArrayList<>();

            @Override
            public <T> T generateStructuredResponse(String prompt, Class<T> responseType) {
                return generateStructuredResponse(prompt, responseType, null);
            }

            @Override
            public <T> T generateStructuredResponse(String prompt, Class<T> responseType, String model) {
                prompts.add(prompt);
                models.add(model);
                FindingDraft draft = new FindingDraft();
                draft.setFactualSummary("County Business Patterns lists 100 establishments.");
                draft.setSupportingEvidence("ESTAB 100");
                draft.setAiInterpretation("This reading is not proof that a customer has the problem.");
                draft.setUnknowns("County Business Patterns does not show willingness to pay or a customer problem.");
                return responseType.cast(draft);
            }
        }

        static class CountingAdapter implements ResearchSourceAdapter {
            private final AtomicInteger calls = new AtomicInteger();

            int calls() {
                return calls.get();
            }

            @Override
            public ResearchData collect(ResearchRequest request) {
                calls.incrementAndGet();
                return new ResearchData(
                        "https://api.census.gov/data/2022/cbp?get=NAME,ESTAB&for=state:06&NAICS2017=31-33",
                        "[[\"NAME\",\"ESTAB\"],[\"California\",\"100\"]]",
                        "abc123"
                );
            }
        }
    }
}
