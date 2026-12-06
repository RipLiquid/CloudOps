package io.github.ripliquid.cloudops.controller;

import java.net.URI;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import io.github.ripliquid.cloudops.model.Incident;
import io.github.ripliquid.cloudops.service.DemoIncidentService;
import io.github.ripliquid.cloudops.service.IncidentService;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/incidents")
public class IncidentController {
    private final IncidentService incidentService;
    private final DemoIncidentService demoIncidentService;

    public IncidentController(IncidentService incidentService, DemoIncidentService demoIncidentService) {
        this.incidentService = incidentService;
        this.demoIncidentService = demoIncidentService;
    }

    @ExceptionHandler({MethodArgumentNotValidException.class, HttpMessageNotReadableException.class})
    ProblemDetail invalidIncident() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Check the incident fields and try again.");
    }

    @ExceptionHandler(ResponseStatusException.class)
    ProblemDetail incidentRequestFailed(ResponseStatusException error) {
        return error.getBody();
    }

    @GetMapping
    public List<Incident> getIncidents(JwtAuthenticationToken authentication) {
        return isAdmin(authentication) ? incidentService.getAllIncidents() : demoIncidentService.getAllIncidents();
    }

    @GetMapping("/{id}")
    public ResponseEntity<Incident> getIncidentById(@PathVariable String id, JwtAuthenticationToken authentication) {
        Incident incident = isAdmin(authentication) ? incidentService.getIncidentById(id)
                : demoIncidentService.getIncidentById(id);
        return incident == null ? ResponseEntity.notFound().build() : ResponseEntity.ok(incident);
    }

    @PostMapping
    public ResponseEntity<Incident> createIncident(@Valid @RequestBody Incident incident,
            JwtAuthenticationToken authentication) {
        Incident created = isAdmin(authentication) ? incidentService.createIncident(incident, actor(authentication))
                : demoIncidentService.createIncident(incident);
        return ResponseEntity.created(URI.create("/api/incidents/" + created.getId())).body(created);
    }

    @PutMapping("/{id}")
    public ResponseEntity<Incident> updateIncident(@PathVariable String id, @Valid @RequestBody Incident incident,
            JwtAuthenticationToken authentication) {
        Incident updated = incidentService.updateIncident(id, incident, actor(authentication));
        return updated == null ? ResponseEntity.notFound().build() : ResponseEntity.ok(updated);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteIncident(@PathVariable String id) {
        return incidentService.deleteIncident(id) ? ResponseEntity.noContent().build() : ResponseEntity.notFound().build();
    }

    private static boolean isAdmin(JwtAuthenticationToken authentication) {
        return authentication.getAuthorities().stream()
                .anyMatch(authority -> "GROUP_Admins".equals(authority.getAuthority()));
    }

    private static String actor(JwtAuthenticationToken authentication) {
        String username = authentication.getToken().getClaimAsString("username");
        return username == null || username.isBlank() ? authentication.getToken().getSubject() : username;
    }
}
