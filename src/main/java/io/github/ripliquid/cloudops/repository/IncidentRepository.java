package io.github.ripliquid.cloudops.repository;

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
import software.amazon.awssdk.services.dynamodb.model.DeleteItemRequest;
import software.amazon.awssdk.services.dynamodb.model.GetItemRequest;
import software.amazon.awssdk.services.dynamodb.model.PutItemRequest;
import software.amazon.awssdk.services.dynamodb.model.ScanRequest;

@Repository
public class IncidentRepository {

    private final DynamoDbClient dynamoDbClient;
    private final String tableName;

    public IncidentRepository(DynamoDbClient dynamoDbClient,
            @Value("${aws.dynamodb.table-name}") String tableName) {
        this.dynamoDbClient = dynamoDbClient;
        this.tableName = tableName;
    }

    public List<Incident> findAll() {
        return dynamoDbClient.scanPaginator(ScanRequest.builder()
                .tableName(tableName)
                .filterExpression("#id <> :demo")
                .expressionAttributeNames(Map.of("#id", "id"))
                .expressionAttributeValues(Map.of(":demo", AttributeValue.fromS(DemoIncidentRepository.STORAGE_KEY)))
                .build()).items().stream().map(IncidentItem::decode).toList();
    }

    public Incident findById(String id) {
        StoredIncident stored = findStoredById(id);
        return stored == null ? null : stored.incident();
    }

    public StoredIncident findStoredById(String id) {
        if (DemoIncidentRepository.STORAGE_KEY.equals(id)) {
            return null;
        }

        Map<String, AttributeValue> item = dynamoDbClient.getItem(GetItemRequest.builder()
                .tableName(tableName)
                .consistentRead(true)
                .key(key(id))
                .build()).item();
        if (item.isEmpty()) {
            return null;
        }

        AttributeValue revision = item.get("revision");
        return new StoredIncident(IncidentItem.decode(item), revision == null ? null : revision.s());
    }

    public Incident save(Incident incident) {
        dynamoDbClient.putItem(PutItemRequest.builder()
                .tableName(tableName)
                .item(versionedItem(incident))
                .conditionExpression("attribute_not_exists(#id)")
                .expressionAttributeNames(Map.of("#id", "id"))
                .build());
        return incident;
    }

    public boolean replace(Incident incident, String expectedRevision) {
        if (DemoIncidentRepository.STORAGE_KEY.equals(incident.getId())) {
            return false;
        }
        PutItemRequest.Builder request = PutItemRequest.builder()
                .tableName(tableName)
                .item(versionedItem(incident))
                .expressionAttributeNames(Map.of("#id", "id", "#revision", "revision"));
        if (expectedRevision == null) {
            request.conditionExpression("attribute_exists(#id) AND attribute_not_exists(#revision)");
        } else {
            request.conditionExpression("attribute_exists(#id) AND #revision = :expected")
                    .expressionAttributeValues(Map.of(":expected", AttributeValue.fromS(expectedRevision)));
        }
        try {
            dynamoDbClient.putItem(request.build());
            return true;
        } catch (ConditionalCheckFailedException conflict) {
            return false;
        }
    }

    public boolean deleteById(String id) {
        if (DemoIncidentRepository.STORAGE_KEY.equals(id)) {
            return false;
        }
        try {
            dynamoDbClient.deleteItem(DeleteItemRequest.builder()
                    .tableName(tableName)
                    .key(key(id))
                    .conditionExpression("attribute_exists(#id)")
                    .expressionAttributeNames(Map.of("#id", "id"))
                    .build());
            return true;
        } catch (ConditionalCheckFailedException missing) {
            return false;
        }
    }

    private static Map<String, AttributeValue> key(String id) {
        return Map.of("id", AttributeValue.fromS(id));
    }

    private static Map<String, AttributeValue> versionedItem(Incident incident) {
        Map<String, AttributeValue> item = new HashMap<>(IncidentItem.encode(incident));
        item.put("revision", AttributeValue.fromS(UUID.randomUUID().toString()));
        return item;
    }

    public record StoredIncident(Incident incident, String revision) {
    }
}
