package io.github.ripliquid.cloudops.model;

import java.time.Instant;

public record IncidentActivity(Instant at, String actor, Type type, String from, String to) {
    public enum Type {
        CREATED,
        STATUS_CHANGED,
        SEVERITY_CHANGED
    }
}
