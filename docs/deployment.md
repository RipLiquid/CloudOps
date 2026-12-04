# Deployment and operations

GitHub Pages hosts the React frontend. Amplify signs users in with Cognito. API Gateway and Spring Security validate the access token, and Spring Security applies the incident role rules. The Spring Boot API runs on Lambda through the AWS Serverless Java Container adapter and uses its execution role to read and write DynamoDB. See the [security review](SECURITY_REVIEW.md) for the role matrix and staging checks.

## CI/CD

The [CI workflow](../.github/workflows/ci.yml) runs backend tests, frontend linting and builds, dependency and credential scans, and publication checks. Successful pushes to `main` deploy the Lambda package with short-lived AWS credentials from OIDC and publish the frontend to GitHub Pages.

The Pages build needs the public Cognito and API variables from [local development](development.md). Configure API Gateway CORS for the deployed browser origin `https://ripliquid.github.io` and the local Vite origin where needed.

## Build the Java packages

Run `.\mvnw.cmd clean package` from the repository root to generate both JARs in `target/`.

| Package | Runtime |
| --- | --- |
| `cloudops-0.0.1-SNAPSHOT.jar` | Local Java, traditional server, or Docker |
| `cloudops-0.0.1-SNAPSHOT-lambda.jar` | AWS Lambda |

## Run the backend in Docker

From the repository root, build and run the backend in Linux container mode.

```powershell
docker build -t cloudops .
docker run --rm -p 127.0.0.1:8080:8080 cloudops
```

Or use the [published image](https://github.com/users/RipLiquid/packages/container/package/cloudops).

```powershell
docker pull ghcr.io/ripliquid/cloudops:latest
docker run --rm -p 127.0.0.1:8080:8080 ghcr.io/ripliquid/cloudops:latest
```

Run `Invoke-RestMethod http://localhost:8080/actuator/health` in a second terminal and check for `UP`. For incident operations, supply a Cognito access token, pass the [AWS settings](development.md#aws-settings) through `--env-file .env.cloudops`, and make AWS credentials available to the container through the default credential chain.

The [container workflow](../.github/workflows/container.yml) publishes a tested `linux/amd64` image. Use `sha-<full commit SHA>` to select a specific build.

## Observability

Use CloudWatch Logs to inspect Lambda initialization, Spring Boot startup, and application errors. Use Lambda metrics in CloudWatch for invocation duration and failures. See the [security review](SECURITY_REVIEW.md#staging-and-release-checks) for the staging log and alert checks.
