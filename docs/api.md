# CloudOps REST API

Deployed routes require a valid Cognito JWT. Send it in the Authorization header.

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

Use `Content-Type: application/json` for create and update requests. Send a title, description, severity, status, and owner. The API generates the identifier on creation.

## Example incident response

```json
{
  "id": "e6aaf449-2886-4571-8df8-b8fafca6c07f",
  "title": "Authentication Service Failure",
  "description": "Users are unable to authenticate.",
  "severity": "CRITICAL",
  "status": "OPEN",
  "owner": "Operations Team"
}
```
