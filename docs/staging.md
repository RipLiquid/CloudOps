# CloudOps staging

The [staging template](../infra/staging.yml) creates a separate Cognito pool, HTTP API, Lambda function, and two DynamoDB tables. Use synthetic records and disposable accounts. The stack is independent of GitHub Pages and the production Lambda deployment.

## Deploy a review build

With Java 21, AWS CLI, and AWS SAM CLI configured for your staging account, run from the repository root.

```powershell
.\mvnw.cmd clean package
sam validate --lint --template-file infra/staging.yml --region ca-central-1
sam deploy --template-file infra/staging.yml --stack-name cloudops-staging --resolve-s3 --capabilities CAPABILITY_IAM --region ca-central-1
```

Set `BrowserOrigin` if you serve a staging frontend from an origin other than `http://localhost:5173`. Set `AlarmTopicArn` to a staging SNS topic to receive alarm notifications. The default records alarm state in CloudWatch.

In the stack's Cognito pool, create a disposable admin and demo user with permanent test passwords. Add them to `Admins` and `DemoUsers` respectively. To try the browser UI locally, use the stack outputs `UserPoolId`, `UserPoolClientId`, and `ApiUrl` in [the frontend settings](development.md).

## Verify a deployed stage

Run the smoke check against the staging stack. It prompts for both accounts without echoing their passwords.

```powershell
python tools/staging_smoke.py --stack cloudops-staging --region ca-central-1
```

The script checks the deployed role and data boundaries, one sample submission, persisted activity, demo TTL configuration, create-route throttling, and the CloudWatch 429 alarm. It removes the admin test record on completion. The demo sample expires under the normal cleanup policy.

Complete these checks with the disposable accounts and staging resources.

- Verify the account recovery process by resetting a disposable account in Cognito and confirming that it can sign in again. The current dashboard supports password sign-in. Verify MFA challenge support before requiring it for dashboard users.
- Review log entries for smoke-check requests in the staging access log group. The template logs request ID, route, and status. It does not log authorization headers or incident bodies.
- Review the `TooManyRequests` alarm and confirm that notifications reach the configured staging SNS topic if one was provided. The smoke check reads the throttle and alarm configuration without sending burst traffic.
