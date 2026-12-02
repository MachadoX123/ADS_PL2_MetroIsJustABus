package com.metroisjustabus.core.staff;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.metroisjustabus.core.domain.User;
import com.metroisjustabus.core.domain.UserRepository;
import com.metroisjustabus.core.dto.LoginRequestDto;
import com.metroisjustabus.core.dto.RegisterRequestDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Integration tests for server-side Staff RBAC enforcement and staff authentication.
 * Traceability: RF-016, RF-017, RNF-009, TASK-RBAC-03.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class StaffRbacIntegrationTest {

    // Matches the BCrypt hash seeded in V15__seed_staff_user.sql
    private static final String SEEDED_STAFF_HASH =
        "$2b$12$PtdVYfwVspiT92J5M7DppeTZqe9qxPE4FcucHVC41tqXCFd4nSmwS";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @BeforeEach
    void setUp() {
        userRepository.deleteAll();
    }

    @Test
    @DisplayName("GET /api/v1/staff/overview without token returns 401 UNAUTHORIZED")
    void getOverview_unauthenticatedVisitor_returnsUnauthorized401() throws Exception {
        mockMvc.perform(get("/api/v1/staff/overview"))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
    }

    @Test
    @DisplayName("GET /api/v1/staff/overview with passenger JWT returns 403 FORBIDDEN")
    void getOverview_authenticatedPassenger_returnsForbidden403() throws Exception {
        RegisterRequestDto register = new RegisterRequestDto(
            "passenger.rbac@metroisjustabus.pt",
            "Password123!",
            "Passenger User"
        );
        MvcResult result = mockMvc.perform(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(register)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.user.role").value("passenger"))
            .andReturn();

        String token = objectMapper.readTree(result.getResponse().getContentAsString())
            .get("token").asText();

        mockMvc.perform(get("/api/v1/staff/overview")
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.error.code").value("FORBIDDEN"))
            .andExpect(jsonPath("$.error.message").value("Insufficient permissions to access this resource"));
    }

    @Test
    @DisplayName("GET /api/v1/staff/overview with staff JWT returns 200 OK")
    void getOverview_authenticatedStaff_returnsOverview200() throws Exception {
        User staff = new User(
            "staff@metroisjustabus.pt",
            SEEDED_STAFF_HASH,
            "Staff Operator",
            "staff"
        );
        userRepository.save(staff);

        LoginRequestDto login = new LoginRequestDto(
            "staff@metroisjustabus.pt",
            "staff@metroisjustabus.pt"
        );
        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(login)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.user.role").value("staff"))
            .andReturn();

        String token = objectMapper.readTree(loginResult.getResponse().getContentAsString())
            .get("token").asText();

        mockMvc.perform(get("/api/v1/staff/overview")
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.email").value("staff@metroisjustabus.pt"))
            .andExpect(jsonPath("$.role").value("staff"))
            .andExpect(jsonPath("$.sections").isArray());
    }

    @Test
    @DisplayName("Public registration always assigns passenger role")
    void register_publicRequest_alwaysAssignsPassengerRole() throws Exception {
        RegisterRequestDto register = new RegisterRequestDto(
            "new.passenger@metroisjustabus.pt",
            "Password123!",
            "New Passenger"
        );
        mockMvc.perform(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(register)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.user.role").value("passenger"));

        User saved = userRepository.findByEmailIgnoreCase("new.passenger@metroisjustabus.pt").orElseThrow();
        org.assertj.core.api.Assertions.assertThat(saved.getRole()).isEqualTo("passenger");
        org.assertj.core.api.Assertions.assertThat(
            passwordEncoder.matches("Password123!", saved.getPasswordHash())
        ).isTrue();
    }
}
