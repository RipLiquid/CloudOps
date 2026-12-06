package io.github.ripliquid.cloudops.service;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import io.github.ripliquid.cloudops.model.Incident;
import io.github.ripliquid.cloudops.model.IncidentActivity;
import io.github.ripliquid.cloudops.model.IncidentStatus;
import io.github.ripliquid.cloudops.model.Severity;
import io.github.ripliquid.cloudops.repository.DemoIncidentRepository;
import io.github.ripliquid.cloudops.repository.DemoIncidentRepository.Entry;

@Service
public class DemoIncidentService {
    static final int MAX_ACTIVE_INCIDENTS = 12;
    private static final int WRITE_ATTEMPTS = 5;
    private static final Duration RETENTION = Duration.ofHours(24);
    private static final String DEMO_ACTOR = "Demo visitor";
    private static final Instant SAMPLE_TIME = Instant.parse("2026-01-15T15:00:00Z");

    private final DemoIncidentRepository repository;

    public DemoIncidentService(DemoIncidentRepository repository) {
        this.repository = repository;
    }

    public List<Incident> getAllIncidents() {
        return Stream.concat(samples().stream(), currentEntries().stream().map(Entry::incident)).toList();
    }

    public Incident getIncidentById(String id) {
        if (!id.startsWith("demo-")) {
            return null;
        }
        return getAllIncidents().stream().filter(incident -> incident.getId().equals(id))
                .findFirst().orElse(null);
    }

    public Incident createIncident(Incident incident) {
        Instant now = Instant.now();
        incident.setId("demo-" + UUID.randomUUID());
        incident.setActivity(List.of(new IncidentActivity(now, DEMO_ACTOR,
                IncidentActivity.Type.CREATED, null, null)));
        Entry newEntry = new Entry(incident, now.plus(RETENTION));

        for (int attempt = 0; attempt < WRITE_ATTEMPTS; attempt++) {
            DemoIncidentRepository.Snapshot snapshot = repository.read();
            List<Entry> active = activeAt(snapshot.entries(), Instant.now());
            if (active.size() >= MAX_ACTIVE_INCIDENTS) {
                throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                        "The shared demo has reached its incident limit. Try again after a sample incident expires.");
            }
            List<Entry> next = new ArrayList<>(active);
            next.add(newEntry);
            if (repository.replace(snapshot.revision(), next)) {
                return incident;
            }
        }
        throw new ResponseStatusException(HttpStatus.CONFLICT, "The demo changed. Please try submitting again.");
    }

    private List<Entry> currentEntries() {
        DemoIncidentRepository.Snapshot snapshot = repository.read();
        List<Entry> active = activeAt(snapshot.entries(), Instant.now());
        if (active.size() != snapshot.entries().size()) {
            repository.replace(snapshot.revision(), active);
        }
        return active;
    }

    private static List<Entry> activeAt(List<Entry> entries, Instant now) {
        return entries.stream().filter(entry -> entry.expiresAt().isAfter(now)).toList();
    }

    private static List<Incident> samples() {
        Incident backup = new Incident("demo-sample-backup", "Backup job delayed",
                "A sample database backup is taking longer than expected.",
                Severity.MEDIUM, IncidentStatus.INVESTIGATING, "Platform");
        backup.setActivity(List.of(
                new IncidentActivity(SAMPLE_TIME, "Sample operator", IncidentActivity.Type.CREATED, null, null),
                new IncidentActivity(SAMPLE_TIME.plusSeconds(900), "Sample operator",
                        IncidentActivity.Type.STATUS_CHANGED, "OPEN", "INVESTIGATING")
        ));
        Incident email = new Incident("demo-sample-mail", "Notification delivery restored",
                "The sample notification queue has recovered and messages are delivering.",
                Severity.HIGH, IncidentStatus.RESOLVED, "Operations");
        email.setActivity(List.of(
                new IncidentActivity(SAMPLE_TIME, "Sample operator", IncidentActivity.Type.CREATED, null, null),
                new IncidentActivity(SAMPLE_TIME.plusSeconds(1800), "Sample operator",
                        IncidentActivity.Type.STATUS_CHANGED, "OPEN", "RESOLVED")
        ));
        return List.of(backup, email);
    }
}
