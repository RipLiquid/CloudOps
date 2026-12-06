package io.github.ripliquid.cloudops.service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import io.github.ripliquid.cloudops.model.Incident;
import io.github.ripliquid.cloudops.model.IncidentActivity;
import io.github.ripliquid.cloudops.model.IncidentActivity.Type;
import io.github.ripliquid.cloudops.repository.IncidentRepository;
import io.github.ripliquid.cloudops.repository.IncidentRepository.StoredIncident;

@Service
public class IncidentService {
    private static final int MAX_ACTIVITY = 50;
    private static final int WRITE_ATTEMPTS = 5;

    private final IncidentRepository incidentRepository;

    public IncidentService(IncidentRepository incidentRepository) {
        this.incidentRepository = incidentRepository;
    }

    public List<Incident> getAllIncidents() {
        return incidentRepository.findAll();
    }

    public Incident getIncidentById(String id) {
        return incidentRepository.findById(id);
    }

    public Incident createIncident(Incident incident, String actor) {
        incident.setId(UUID.randomUUID().toString());
        incident.setActivity(List.of(new IncidentActivity(Instant.now(), actor, Type.CREATED, null, null)));
        return incidentRepository.save(incident);
    }

    public Incident updateIncident(String id, Incident updated, String actor) {
        updated.setId(id);
        for (int attempt = 0; attempt < WRITE_ATTEMPTS; attempt++) {
            StoredIncident stored = incidentRepository.findStoredById(id);
            if (stored == null) {
                return null;
            }
            updated.setActivity(updatedActivity(stored.incident(), updated, actor));
            if (incidentRepository.replace(updated, stored.revision())) {
                return updated;
            }
        }
        throw new ResponseStatusException(HttpStatus.CONFLICT, "The incident changed. Please try saving again.");
    }

    public boolean deleteIncident(String id) {
        return incidentRepository.deleteById(id);
    }

    private static List<IncidentActivity> updatedActivity(Incident existing, Incident updated, String actor) {
        List<IncidentActivity> activity = new ArrayList<>(existing.getActivity());
        Instant now = Instant.now();
        if (existing.getStatus() != updated.getStatus()) {
            activity.add(new IncidentActivity(now, actor, Type.STATUS_CHANGED,
                    existing.getStatus().name(), updated.getStatus().name()));
        }
        if (existing.getSeverity() != updated.getSeverity()) {
            activity.add(new IncidentActivity(now, actor, Type.SEVERITY_CHANGED,
                    existing.getSeverity().name(), updated.getSeverity().name()));
        }
        if (activity.size() > MAX_ACTIVITY) {
            int keepCreation = activity.getFirst().type() == Type.CREATED ? 1 : 0;
            activity.subList(keepCreation, keepCreation + activity.size() - MAX_ACTIVITY).clear();
        }
        return activity;
    }
}
