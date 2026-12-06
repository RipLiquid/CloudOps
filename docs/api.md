# CloudOps REST API

Incident routes require a valid Cognito access token. Send it in the Authorization header.

```http
Authorization: Bearer <JWT>
```

| Method | Endpoint | Description |
|---|---|---|
| GET | `/api/incidents` | List incidents |
| GET | `/api/incidents/{id}` | Retrieve an incident |
| POST | `/api/incidents` | Create an incident |
| PUT | `/api/incidents/{id}` | Update an incident |
| DELETE | `/api/incidents/{id}` | Delete an incident |

Use `Content-Type: application/json` for create and update requests. The API generates a UUID on creation.

| Field | Accepted values |
| --- | --- |
| `title` | Nonblank text, up to 160 characters |
| `description` | Nonblank text, up to 4,000 characters |
| `severity` | `LOW`, `MEDIUM`, `HIGH`, `CRITICAL` |
| `status` | `OPEN`, `INVESTIGATING`, `RESOLVED`, `CLOSED` |
| `owner` | Nonblank text, up to 100 characters |

See the [role matrix](SECURITY_REVIEW.md#incident-access) for permissions.

Demo users work with a separate sample dataset and receive `404` for private incident IDs. The shared demo accepts up to 12 active submissions, in addition to the built-in samples. Submissions expire after 24 hours. At capacity, create requests return `429`.

The read-only `activity` array records creation and later changes to status or severity. Events include the server timestamp, actor, and previous and new values where applicable. The API keeps up to 50 events per incident, including its creation event when recorded. Existing incidents begin recording history on their next status or severity change.

## Example incident response

```json
{
  "id": "e6aaf449-2886-4571-8df8-b8fafca6c07f",
  "title": "Authentication Service Failure",
  "description": "Users are unable to authenticate.",
  "severity": "CRITICAL",
  "status": "OPEN",
  "owner": "Operations Team",
  "activity": [
    {
      "at": "2026-01-15T15:00:00Z",
      "actor": "operator",
      "type": "CREATED",
      "from": null,
      "to": null
    }
  ]
}
```
