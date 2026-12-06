# CloudOps

[![CI/CD](https://github.com/RipLiquid/CloudOps/actions/workflows/ci.yml/badge.svg)](https://github.com/RipLiquid/CloudOps/actions/workflows/ci.yml)

CloudOps is an incident dashboard for tracking severity, status, and ownership. It includes Light, Dark, and OLED Black themes.

## Try the demo

[Open CloudOps](https://ripliquid.github.io/CloudOps/) and sign in with the shared demo account.

```text
Username: cloudops-demo
Password: CloudOpsDemo!2026
```

Demo users can view and create sample incidents in a separate dataset. New samples expire after 24 hours. Admins can edit and delete private incidents. Open **Activity** on an incident to see its recorded changes.

## How it works

React runs on GitHub Pages and signs in through Cognito. API Gateway routes requests to Spring Boot on AWS Lambda, with incidents stored in DynamoDB.

## Run locally

Install Java 21 and Node.js 22 with npm. From the repository root, start the backend in PowerShell.

```powershell
.\mvnw.cmd spring-boot:run
```

Check the backend at [localhost:8080/actuator/health](http://localhost:8080/actuator/health).

Create `frontend/.env.local` with your Cognito pool, app client, and API URL.

```dotenv
VITE_COGNITO_USER_POOL_ID=your-user-pool-id
VITE_COGNITO_CLIENT_ID=your-app-client-id
VITE_API_URL=https://your-api-gateway-url/stage
```

In a second terminal, start the frontend and open [localhost:5173/CloudOps/](http://localhost:5173/CloudOps/).

```powershell
cd frontend
npm ci
npm run dev
```

For local API calls from the browser and DynamoDB credentials, see the [local development guide](docs/development.md).

## Docs

- [Developer docs](docs/README.md) for the API, Docker, deployment, and operations
- [Security policy](SECURITY.md)
