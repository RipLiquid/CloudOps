# CloudOps

[![CloudOps CI/CD](https://github.com/RipLiquid/CloudOps/actions/workflows/ci.yml/badge.svg)](https://github.com/RipLiquid/CloudOps/actions/workflows/ci.yml)

Use CloudOps to create, assign, and track incidents from a web dashboard. [Open the live dashboard](https://ripliquid.github.io/CloudOps/).

## Public Demo Access

Use this shared Cognito demo account to explore the live application.

```text
Username: cloudops-demo
Password: CloudOpsDemo!2026
```

The account belongs to `DemoUsers` and can view and create incidents. Editing and deleting require the separate `Admins` group. Use sample incidents and leave personal or sensitive details out of the demo.

## Dashboard

![CloudOps Dashboard](images/cloudops-dashboard.png)

*Track open incidents, review their severity and status, and update records from the dashboard.*

## Architecture

The React dashboard runs on GitHub Pages and signs users in through Amazon Cognito. API Gateway validates the JWT before forwarding incident requests to Spring Boot on AWS Lambda. The backend uses its IAM role to read and write DynamoDB and sends logs to CloudWatch.

Spring Boot runs through the AWS Serverless Java Container adapter. GitHub Actions packages and deploys the Lambda build using OIDC.

---

## Features

- Create, view, update, and delete incident records.
- Track each incident's severity, status, and owner.
- See incident counts and status in the dashboard.

---

## Technology Stack

| Layer | Tools |
|---|---|
| Frontend | React, Vite, AWS Amplify, GitHub Pages |
| Backend | Java 21, Spring Boot, Maven, AWS SDK and Serverless Java Container |
| AWS | Cognito, API Gateway, Lambda, DynamoDB, IAM, CloudWatch |

---

## Incident Model

| Field | Description |
|---|---|
| `id` | Generated UUID |
| `title` | Incident title |
| `description` | Incident details |
| `severity` | `LOW`, `MEDIUM`, `HIGH`, or `CRITICAL` |
| `status` | `OPEN`, `INVESTIGATING`, `RESOLVED`, or `CLOSED` |
| `owner` | Person or team responsible |

---

## REST API

Use `GET` and `POST` at `/api/incidents` to list and create incidents. Use `GET`, `PUT`, and `DELETE` at `/api/incidents/{id}` for individual records. Deployed routes require a Cognito JWT. See the [API guide](docs/api.md) for the request headers and an example response.

---

# Security

To report a vulnerability, see the [security policy](SECURITY.md).

- Cognito issues short-lived JWTs for the `Admins` and `DemoUsers` groups. API Gateway validates tokens for deployed routes.
- Spring Security also checks the access token type, issuer, expiry, app client, and group permissions. See the [security review](docs/SECURITY_REVIEW.md) for the role matrix, publishing controls, and staging checks.
- The Lambda IAM role can get, put, delete, and scan items in the CloudOps DynamoDB table. The runtime provides the role's temporary credentials.
- GitHub Actions exchanges an OIDC token for temporary AWS credentials through a deployment role scoped to this repository and its Lambda deployment.
- API Gateway CORS permits the local Vite origin (`http://localhost:5173`) and the production origin (`https://ripliquid.github.io`).

---

# CI/CD Pipeline

The [CI workflow](.github/workflows/ci.yml) runs backend tests, frontend linting, npm advisory and credential scans, and publication checks on pushes and pull requests targeting `main`. Successful pushes to `main` also deploy the Lambda JAR using OIDC and publish the checked React build to GitHub Pages.

---

# Application Packaging

Run `.\mvnw.cmd clean package` from the repository root to build both JARs in `target/`.

| JAR | Where it runs |
|---|---|
| `cloudops-0.0.1-SNAPSHOT.jar` | Local Java, Docker, or a traditional server |
| `cloudops-0.0.1-SNAPSHOT-lambda.jar` | AWS Lambda |

---

# Project Structure

```text
CloudOps/
|
|-- .github/
|   `-- workflows/
|       `-- ci.yml
|
|-- frontend/
|   |-- src/
|   |   |-- App.jsx
|   |   |-- App.css
|   |   |-- amplify.js
|   |   `-- main.jsx
|   |
|   |-- package.json
|   |-- package-lock.json
|   `-- vite.config.js
|
|-- src/
|   |-- main/
|   |   |-- java/io/github/ripliquid/cloudops/
|   |   |   |-- config/
|   |   |   |-- controller/
|   |   |   |-- lambda/
|   |   |   |-- model/
|   |   |   |-- repository/
|   |   |   `-- service/
|   |   |
|   |   `-- resources/
|   |
|   `-- test/
|
|-- images/
|-- Dockerfile
|-- .dockerignore
|-- .gitignore
|-- pom.xml
`-- README.md
```

---

# Local Development

1. Install Java 21 and Node.js 22 with npm. These match CI.
2. From the repository root, start the backend in PowerShell.

   ```powershell
   .\mvnw.cmd spring-boot:run
   ```

   The health endpoint is `http://localhost:8080/actuator/health`.

3. Create `frontend/.env.local` with your Cognito and API settings. Use `http://localhost:8080` as the API URL when testing against the local backend.

   ```env
   VITE_COGNITO_USER_POOL_ID=your-user-pool-id
   VITE_COGNITO_CLIENT_ID=your-client-id
   VITE_API_URL=your-api-gateway-url
   ```

4. In a second terminal, start the frontend and open `http://localhost:5173`.

   ```powershell
   cd frontend
   npm ci
   npm run dev
   ```

For incident operations, the local backend needs access to its configured DynamoDB table through the AWS credential chain. Keep credentials and JWTs out of Git.

---

# Testing

## Backend Tests

Run:

```powershell
.\mvnw.cmd test
```

The backend test suite covers:

- Service behavior
- REST controller endpoints
- Validation
- CRUD operations
- Application startup

---

## Frontend Linting

```powershell
cd frontend
npm run lint
```

---

## Frontend Production Build

```powershell
npm run build
```

Backend tests, frontend linting, and frontend production builds are also executed automatically by GitHub Actions.

---

# Docker

Build and run the Java backend from the repository root with Docker in Linux container mode.

```powershell
docker build -t cloudops .
docker run --rm -p 127.0.0.1:8080:8080 cloudops
```

Or pull and run the [published image](https://github.com/users/RipLiquid/packages/container/package/cloudops).

```powershell
docker pull ghcr.io/ripliquid/cloudops:latest
docker run --rm -p 127.0.0.1:8080:8080 ghcr.io/ripliquid/cloudops:latest
```

From a second terminal, run `Invoke-RestMethod http://localhost:8080/actuator/health` and look for `UP`. Incident routes require a Cognito JWT. For your own AWS environment, pass `--env-file .env.cloudops` to `docker run` and set `AWS_REGION`, `AWS_DYNAMODB_TABLE_NAME`, `SPRING_SECURITY_OAUTH2_RESOURCESERVER_JWT_ISSUER_URI`, and `SPRING_SECURITY_OAUTH2_RESOURCESERVER_JWT_JWK_SET_URI`. Supply credentials through the AWS credential chain.

The [container workflow](.github/workflows/container.yml) publishes a `linux/amd64` backend image. Use the `sha-<full commit SHA>` tag for a repeatable version.

---

# Observability

AWS Lambda sends application logs to Amazon CloudWatch.

CloudWatch provides visibility into:

- Lambda initialization
- Spring Boot startup
- API requests
- Runtime exceptions
- Invocation duration
- Function failures

---

# Current Status

CloudOps currently includes:

- Full CRUD incident management
- Public React deployment
- Public Cognito demo account
- Cognito `Admins` and `DemoUsers` groups
- AWS-hosted Java backend
- DynamoDB cloud persistence
- Cognito authentication
- JWT API authorization
- GitHub Actions CI/CD
- GitHub-to-AWS OIDC authentication
- Automated Lambda deployment
- Automated GitHub Pages deployment
- Separate Docker and Lambda JAR packaging
- Docker container support
- Spring Boot Actuator health checks
- CloudWatch logging
- Automated testing

---

# What This Project Demonstrates

CloudOps demonstrates practical experience with:

- Full-stack software engineering
- Java and Spring Boot
- React
- REST API design
- AWS serverless architecture
- Amazon Cognito authentication
- JWT authorization
- Cognito identity groups
- NoSQL cloud databases
- IAM and least-privilege security
- AWS STS
- GitHub Actions CI/CD
- Automated AWS deployment
- Docker containerization
- Automated testing
- Production frontend hosting
- Cloud observability
