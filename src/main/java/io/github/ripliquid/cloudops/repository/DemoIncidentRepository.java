package io.github.ripliquid.cloudops.repository;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Repository;

import io.github.ripliquid.cloudops.model.Incident;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.ConditionalCheckFailedException;
import software.amazon.awssdk.services.dynamodb.model.GetItemRequest;
import software.amazon.awssdk.services.dynamodb.model.PutItemRequest;

@Repository
public class DemoIncidentRepository {
    static final String STORAGE_KEY = "cloudops-demo-v1";
    private static final Map<String, AttributeValue> KEY = Map.of("id", AttributeValue.fromS(STORAGE_KEY));

    private final DynamoDbClient dynamoDbClient;
    private final String tableName;

    public DemoIncidentRepository(DynamoDbClient dynamoDbClient,
            @Value("${aws.dynamodb.demo-table-name}") String tableName) {
        this.dynamoDbClient = dynamoDbClient;
        this.tableName = tableName;
    }

    public Snapshot read() {
        Map<String, AttributeValue> item = dynamoDbClient.getItem(GetItemRequest.builder()
                .tableName(tableName)
                .key(KEY)
                .consistentRead(true)
                .build()).item();
        if (item.isEmpty()) {
            return new Snapshot(null, List.of());
        }
        List<Entry> entries = item.get("entries").l().stream().map(AttributeValue::m)
                .map(entry -> new Entry(IncidentItem.decode(entry.get("incident").m()),
                        Instant.ofEpochSecond(Long.parseLong(entry.get("expiresAt").n()))))
                .toList();
        return new Snapshot(item.get("revision").s(), entries);
    }

    public boolean replace(String expectedRevision, List<Entry> entries) {
        Map<String, AttributeValue> item = new HashMap<>(KEY);
        item.put("revision", AttributeValue.fromS(UUID.randomUUID().toString()));
        item.put("entries", AttributeValue.fromL(entries.stream().map(entry -> AttributeValue.fromM(Map.of(
                "incident", AttributeValue.fromM(IncidentItem.encode(entry.incident())),
                "expiresAt", AttributeValue.fromN(Long.toString(entry.expiresAt().getEpochSecond()))
        ))).toList()));
        entries.stream().map(Entry::expiresAt).max(Instant::compareTo).ifPresent(expiry ->
                item.put("expiresAt", AttributeValue.fromN(Long.toString(expiry.getEpochSecond()))));

        PutItemRequest.Builder request = PutItemRequest.builder().tableName(tableName).item(item);
        if (expectedRevision == null) {
            request.conditionExpression("attribute_not_exists(#id)")
                    .expressionAttributeNames(Map.of("#id", "id"));
        } else {
            request.conditionExpression("#revision = :expected")
                    .expressionAttributeNames(Map.of("#revision", "revision"))
                    .expressionAttributeValues(Map.of(":expected", AttributeValue.fromS(expectedRevision)));
        }
        try {
            dynamoDbClient.putItem(request.build());
            return true;
        } catch (ConditionalCheckFailedException conflict) {
            return false;
        }
    }

    public record Snapshot(String revision, List<Entry> entries) {
    }

    public record Entry(Incident incident, Instant expiresAt) {
    }
}
