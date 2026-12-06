# Local development

Install Java 21 and Node.js 22 with npm. Backend code and tests live in `src/main/` and `src/test/`. The React app lives in `frontend/`.

From the repository root, start the backend in PowerShell.

```powershell
.\mvnw.cmd spring-boot:run
```

Check the backend at `http://localhost:8080/actuator/health`.

Create `frontend/.env.local` with the public Cognito identifiers and the API base URL for your environment.

```dotenv
VITE_COGNITO_USER_POOL_ID=your-user-pool-id
VITE_COGNITO_CLIENT_ID=your-app-client-id
VITE_API_URL=https://your-api-gateway-url/stage
```

In a second terminal, start Vite and open `http://localhost:5173/CloudOps/`.

```powershell
cd frontend
npm ci
npm run dev
```

The API must allow the local browser origin `http://localhost:5173`. A frontend request to a local backend on port 8080 crosses origins, so it needs local CORS configuration or a same-origin proxy.

## AWS settings

The backend needs AWS credentials from the default credential chain to use DynamoDB. For a separate environment, set these variables.

| Variable | Value |
| --- | --- |
| `AWS_REGION` | Region for the incident table |
| `AWS_DYNAMODB_TABLE_NAME` | Incident table name |
| `AWS_DYNAMODB_DEMO_TABLE_NAME` | Optional dedicated demo table name with the same `id` key |
| `SPRING_SECURITY_OAUTH2_RESOURCESERVER_JWT_ISSUER_URI` | Cognito user pool issuer URL |
| `SPRING_SECURITY_OAUTH2_RESOURCESERVER_JWT_JWK_SET_URI` | Issuer URL with `/.well-known/jwks.json` appended |
| `CLOUDOPS_SECURITY_COGNITO_CLIENT_ID` | Cognito app client ID, matching `VITE_COGNITO_CLIENT_ID` |

Keep credentials and tokens out of Git.

## Checks

Run `.\mvnw.cmd test` from the repository root. The Java tests cover startup, incident operations, input validation, and authorization.

From `frontend/`, run `npm run lint`, `npm run build`, and `npm run check:publication`.
