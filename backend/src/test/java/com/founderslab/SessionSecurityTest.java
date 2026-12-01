package com.founderslab;

import com.founderslab.founder.Founder;
import com.founderslab.founder.FounderRepository;
import com.founderslab.founder.WorkspaceMember;
import com.founderslab.founder.WorkspaceMemberId;
import com.founderslab.founder.WorkspaceMemberRepository;
import com.founderslab.security.GlobalRateLimitFilter;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class SessionSecurityTest {

    private static final UUID WORKSPACE_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");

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
    private JdbcTemplate jdbc;

    @Autowired
    private FounderRepository founders;

    @Autowired
    private WorkspaceMemberRepository members;

    @Autowired
    private SecurityFilterChain securityFilterChain;

    @Test
    void apiRequestsPassThroughTheGlobalRateLimit() {
        org.junit.jupiter.api.Assertions.assertTrue(securityFilterChain.getFilters().stream()
                .anyMatch(filter -> filter instanceof GlobalRateLimitFilter));
    }

    @Test
    void flywayCreatesTheFoundationSchema() {
        Integer tables = jdbc.queryForObject(
                "select count(*) from information_schema.tables where table_schema = 'public' and table_name = 'research_finding'",
                Integer.class
        );
        org.junit.jupiter.api.Assertions.assertEquals(1, tables);
    }

    @Test
    void sessionWithoutAuthenticationIsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/v1/session"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.path").value("/api/v1/session"))
                .andExpect(jsonPath("$.fieldErrors").isArray());
    }

    @Test
    void unknownAccountIsForbidden() throws Exception {
        mockMvc.perform(get("/api/v1/session").with(user("stranger@example.com")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.fieldErrors").isArray());
    }

    @Test
    void nickSignsInWithPassword() throws Exception {
        signInAndReadSession("nick", "nick@localhost");
    }

    @Test
    void paulSignsInWithPassword() throws Exception {
        signInAndReadSession("paul", "paul@localhost");
    }

    @Test
    void zachSignsInWithPassword() throws Exception {
        signInAndReadSession("zach", "zach@localhost");
    }

    @Test
    void wrongPasswordIsUnauthorized() throws Exception {
        mockMvc.perform(post("/api/v1/login")
                        .with(csrf())
                        .param("username", "nick")
                        .param("password", "nope"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.fieldErrors").isArray());
    }

    @Test
    void memberCanReadTheModelName() throws Exception {
        mockMvc.perform(get("/api/v1/model").with(user("nick")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.model").value("gpt-6.2-astra"))
                .andExpect(jsonPath("$.models.length()").value(8))
                .andExpect(jsonPath("$.models[0]").value("gpt-6.2-astra"))
                .andExpect(jsonPath("$.models[1]").value("gpt-6.2-sol"))
                .andExpect(jsonPath("$.models[7]").value("gpt-5.6-sol"))
                .andExpect(jsonPath("$.items").doesNotExist())
                .andExpect(content().string(not(containsString("AI_API_KEY"))));
    }

    @Test
    void memberCanReadTheSession() throws Exception {
        Founder founder = founders.save(new Founder("Ada", "ada@example.com"));
        members.save(new WorkspaceMember(new WorkspaceMemberId(WORKSPACE_ID, founder.getId())));

        mockMvc.perform(get("/api/v1/session").with(user("ada@example.com")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("ada@example.com"))
                .andExpect(jsonPath("$.name").value("Ada"))
                .andExpect(jsonPath("$.pictureUrl").doesNotExist())
                .andExpect(jsonPath("$.role").value("FOUNDER"))
                .andExpect(jsonPath("$.workspaceId").value(WORKSPACE_ID.toString()));
    }

    @Test
    void openApiDocumentsTheSessionRoute() throws Exception {
        String body = mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/v1/session'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/model'].get").exists())
                .andReturn()
                .getResponse()
                .getContentAsString();
        Path output = Path.of("target", "openapi.json");
        Files.createDirectories(output.getParent());
        Files.writeString(output, body);
    }

    private void signInAndReadSession(String username, String email) throws Exception {
        MvcResult login = mockMvc.perform(post("/api/v1/login")
                        .with(csrf())
                        .param("username", username)
                        .param("password", "password"))
                .andExpect(status().isNoContent())
                .andReturn();

        mockMvc.perform(get("/api/v1/session").session((MockHttpSession) login.getRequest().getSession(false)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.name").value(username))
                .andExpect(jsonPath("$.pictureUrl").doesNotExist())
                .andExpect(jsonPath("$.role").value("FOUNDER"))
                .andExpect(jsonPath("$.workspaceId").value(WORKSPACE_ID.toString()));
    }
}
