package io.github.ripliquid.cloudops.controller;

import java.util.List;

import org.junit.jupiter.api.Test;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.ripliquid.cloudops.config.SecurityConfig;
import io.github.ripliquid.cloudops.model.Incident;
import io.github.ripliquid.cloudops.model.IncidentStatus;
import io.github.ripliquid.cloudops.model.Severity;
import io.github.ripliquid.cloudops.service.IncidentService;
import io.github.ripliquid.cloudops.service.DemoIncidentService;

@WebMvcTest(IncidentController.class)
@Import(SecurityConfig.class)
class IncidentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private IncidentService incidentService;

    @MockitoBean
    private DemoIncidentService demoIncidentService;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    private RequestPostProcessor demoUser() {
        return jwt().authorities(
                new SimpleGrantedAuthority(
                        "GROUP_DemoUsers"
                )
        );
    }

    private RequestPostProcessor adminUser() {
        return jwt().jwt(token -> token.claim("username", "operator")).authorities(
                new SimpleGrantedAuthority(
                        "GROUP_Admins"
                )
        );
    }

    private static final String INCIDENT_JSON = """
            {
                "title": "Storage Failure",
                "description": "Uploads are unavailable.",
                "severity": "HIGH",
                "status": "OPEN",
                "owner": "Daniyal"
            }
            """;

    private static final String UPDATED_INCIDENT_JSON = """
            {
                "title": "Storage Failure Updated",
                "description": "Storage is recovering.",
                "severity": "MEDIUM",
                "status": "INVESTIGATING",
                "owner": "Daniyal"
            }
            """;

    @Test
    void authenticatedUserWithoutIncidentRoleCannotViewIncidents() throws Exception {
        mockMvc.perform(get("/api/incidents").with(jwt()))
                .andExpect(status().isForbidden());
        verifyNoInteractions(incidentService, demoIncidentService);
    }

    @Test
    void oversizedIncidentIsRejectedBeforeSaving() throws Exception {
        String content = INCIDENT_JSON.replace("Storage Failure", "x".repeat(161));

        mockMvc.perform(post("/api/incidents").with(demoUser())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(content))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Check the incident fields and try again."));
        verifyNoInteractions(incidentService, demoIncidentService);
    }

    @Test
    void anonymousUserCannotViewIncidents()
            throws Exception {

        mockMvc.perform(
                get("/api/incidents")
        )
        .andExpect(
                status().isUnauthorized()
        );
    }

    @Test
    void demoUserCanViewIncidents()
            throws Exception {

        Incident incident = new Incident(
                "test-id-1",
                "Authentication API Down",
                "Users are unable to log in.",
                Severity.CRITICAL,
                IncidentStatus.INVESTIGATING,
                "Daniyal"
        );

        when(
                demoIncidentService.getAllIncidents()
        ).thenReturn(
                List.of(incident)
        );

        mockMvc.perform(
                get("/api/incidents")
                        .with(demoUser())
        )
        .andExpect(
                status().isOk()
        )
        .andExpect(
                jsonPath("$[0].id")
                        .value("test-id-1")
        );
        verifyNoInteractions(incidentService);
    }

    @Test
    void demoUserCanViewIncidentById()
            throws Exception {

        Incident incident = new Incident(
                "test-id-1",
                "Authentication API Down",
                "Users are unable to log in.",
                Severity.CRITICAL,
                IncidentStatus.INVESTIGATING,
                "Daniyal"
        );

        when(
                demoIncidentService.getIncidentById(
                        "test-id-1"
                )
        ).thenReturn(incident);

        mockMvc.perform(
                get("/api/incidents/test-id-1")
                        .with(demoUser())
        )
        .andExpect(
                status().isOk()
        )
        .andExpect(
                jsonPath("$.id")
                        .value("test-id-1")
        );
    }

    @Test
    void demoUserCanCreateIncident()
            throws Exception {

        Incident created = new Incident(
                "generated-id",
                "Storage Failure",
                "Uploads are unavailable.",
                Severity.HIGH,
                IncidentStatus.OPEN,
                "Daniyal"
        );

        when(
                demoIncidentService.createIncident(
                        any(Incident.class)
                )
        ).thenReturn(created);

        mockMvc.perform(
                post("/api/incidents")
                        .with(demoUser())
                        .contentType(
                                MediaType.APPLICATION_JSON
                        )
                        .content(INCIDENT_JSON)
        )
        .andExpect(
                status().isCreated()
        )
        .andExpect(
                jsonPath("$.id")
                        .value("generated-id")
        );
        verifyNoInteractions(incidentService);
    }

    @Test
    void demoUserCannotEditIncident()
            throws Exception {

        mockMvc.perform(
                put("/api/incidents/test-id-1")
                        .with(demoUser())
                        .contentType(
                                MediaType.APPLICATION_JSON
                        )
                        .content(
                                UPDATED_INCIDENT_JSON
                        )
        )
        .andExpect(
                status().isForbidden()
        );
    }

    @Test
    void demoUserCannotDeleteIncident()
            throws Exception {

        mockMvc.perform(
                delete("/api/incidents/test-id-1")
                        .with(demoUser())
        )
        .andExpect(
                status().isForbidden()
        );
    }

    @Test
    void adminUserCanEditIncident()
            throws Exception {

        Incident updated = new Incident(
                "test-id-1",
                "Storage Failure Updated",
                "Storage is recovering.",
                Severity.MEDIUM,
                IncidentStatus.INVESTIGATING,
                "Daniyal"
        );

        when(
                incidentService.updateIncident(
                        any(String.class),
                        any(Incident.class),
                        eq("operator")
                )
        ).thenReturn(updated);

        mockMvc.perform(
                put("/api/incidents/test-id-1")
                        .with(adminUser())
                        .contentType(
                                MediaType.APPLICATION_JSON
                        )
                        .content(
                                UPDATED_INCIDENT_JSON
                        )
        )
        .andExpect(
                status().isOk()
        )
        .andExpect(
                jsonPath("$.id")
                        .value("test-id-1")
        );
    }

    @Test
    void adminUserCanDeleteIncident()
            throws Exception {

        when(
                incidentService.deleteIncident(
                        "test-id-1"
                )
        ).thenReturn(true);

        mockMvc.perform(
                delete("/api/incidents/test-id-1")
                        .with(adminUser())
        )
        .andExpect(
                status().isNoContent()
        );
    }

    @Test
    void demoUserGets404ForMissingIncident()
            throws Exception {

        when(
                demoIncidentService.getIncidentById(
                        "missing-id"
                )
        ).thenReturn(null);

        mockMvc.perform(
                get("/api/incidents/missing-id")
                        .with(demoUser())
        )
        .andExpect(
                status().isNotFound()
        );
        verifyNoInteractions(incidentService);
    }

    @Test
    void adminListUsesThePrivateDataset() throws Exception {
        mockMvc.perform(get("/api/incidents").with(adminUser())).andExpect(status().isOk());
        verify(incidentService).getAllIncidents();
        verifyNoInteractions(demoIncidentService);
    }

    @Test
    void mapsDemoCapacityToTooManyRequests() throws Exception {
        when(demoIncidentService.createIncident(any())).thenThrow(
                new org.springframework.web.server.ResponseStatusException(
                        org.springframework.http.HttpStatus.TOO_MANY_REQUESTS, "Demo quota reached."));
        mockMvc.perform(post("/api/incidents").with(demoUser())
                        .contentType(MediaType.APPLICATION_JSON).content(INCIDENT_JSON))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.detail").value("Demo quota reached."));
    }

    @Test
    void demoUserCannotCreateInvalidIncident()
            throws Exception {

        String invalidIncident = """
                {
                    "title": "",
                    "description": "",
                    "severity": "HIGH",
                    "status": "OPEN",
                    "owner": ""
                }
                """;

        mockMvc.perform(
                post("/api/incidents")
                        .with(demoUser())
                        .contentType(
                                MediaType.APPLICATION_JSON
                        )
                        .content(
                                invalidIncident
                        )
        )
        .andExpect(
                status().isBadRequest()
        );
    }
}
