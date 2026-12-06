package io.github.ripliquid.cloudops.repository;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

import io.github.ripliquid.cloudops.model.Incident;
import io.github.ripliquid.cloudops.model.IncidentActivity;
import io.github.ripliquid.cloudops.model.IncidentStatus;
import io.github.ripliquid.cloudops.model.Severity;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;

final class IncidentItem {
    private IncidentItem() {
    }

    static Map<String, AttributeValue> encode(Incident incident) {
        return Map.of(
                "id", AttributeValue.fromS(incident.getId()),
                "title", AttributeValue.fromS(incident.getTitle()),
                "description", AttributeValue.fromS(incident.getDescription()),
                "severity", AttributeValue.fromS(incident.getSeverity().name()),
                "status", AttributeValue.fromS(incident.getStatus().name()),
                "owner", AttributeValue.fromS(incident.getOwner()),
                "activity", AttributeValue.fromL(incident.getActivity().stream()
                        .map(IncidentItem::encodeActivity).toList())
        );
    }

    static Incident decode(Map<String, AttributeValue> item) {
        Incident incident = new Incident(
                item.get("id").s(),
                item.get("title").s(),
                item.get("description").s(),
                Severity.valueOf(item.get("severity").s()),
                IncidentStatus.valueOf(item.get("status").s()),
                item.get("owner").s()
        );
        if (item.containsKey("activity")) {
            incident.setActivity(item.get("activity").l().stream()
                    .map(value -> decodeActivity(value.m())).toList());
        }
        return incident;
    }

    private static AttributeValue encodeActivity(IncidentActivity activity) {
        Map<String, AttributeValue> event = new HashMap<>();
        event.put("at", AttributeValue.fromS(activity.at().toString()));
        event.put("actor", AttributeValue.fromS(activity.actor()));
        event.put("type", AttributeValue.fromS(activity.type().name()));
        if (activity.from() != null) {
            event.put("from", AttributeValue.fromS(activity.from()));
        }
        if (activity.to() != null) {
            event.put("to", AttributeValue.fromS(activity.to()));
        }
        return AttributeValue.fromM(event);
    }

    private static IncidentActivity decodeActivity(Map<String, AttributeValue> event) {
        return new IncidentActivity(
                Instant.parse(event.get("at").s()),
                event.get("actor").s(),
                IncidentActivity.Type.valueOf(event.get("type").s()),
                event.containsKey("from") ? event.get("from").s() : null,
                event.containsKey("to") ? event.get("to").s() : null
        );
    }
}
