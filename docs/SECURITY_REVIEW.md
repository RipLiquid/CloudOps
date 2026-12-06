# CloudOps security review

CloudOps uses Cognito for sign-in, API Gateway and Spring Security for API authorization, and DynamoDB for incidents. The app uses the same role rules in all display themes. The public demo account is shared, so a demo session is unsuitable for personal or sensitive data.

## Incident access

| Principal | Read | Create | Edit | Delete |
| --- | --- | --- | --- | --- |
| No valid access token | 401 | 401 | 401 | 401 |
| Valid token with neither incident group | 403 | 403 | 403 | 403 |
| `DemoUsers` | Sample dataset | Sample dataset | 403 | 403 |
| `Admins` | Private dataset | Private dataset | Private dataset | Private dataset |

Spring validates the signature, issuer, expiry, `token_use=access`, and app client before applying the group rules. If you use a different Cognito app client, configure `CLOUDOPS_SECURITY_COGNITO_CLIENT_ID` on the backend as well as `VITE_COGNITO_CLIENT_ID` on the frontend. Keep the API Gateway authorizer aligned with the chosen pool and client.

The API limits titles to 160 characters, descriptions to 4,000, and owners to 100. The form mirrors those limits. The backend still enforces its own limits for direct API requests and returns a generic validation error without echoing submitted values.

Demo incidents use a reserved DynamoDB item excluded from admin reads and writes. The deployment can place that item in a dedicated table by setting `AWS_DYNAMODB_DEMO_TABLE_NAME`. Demo reads hide expired submissions at once and prune them on access. Conditional writes enforce the cap of 12 active submissions even when two visitors submit at the same time. A table with DynamoDB TTL set to `expiresAt` can retire the demo item when all its submissions expire and traffic stops.

The private incident timeline takes actor identity from the verified token, and demo submissions display a shared **Demo visitor** label. The history records creation and status or severity changes in the same write as the incident. Concurrent updates retry against the newest revision. The timeline is tied to the incident and is removed when the incident is deleted.

## Publication

Only the checked Vite `frontend/dist` output is published. The build sets a meta Content Security Policy that allows connections to the configured Cognito region and API origin and allows same-origin scripts and styles. The entry script and stylesheet carry SHA-384 integrity attributes. CI checks the published files, runs an npm advisory audit, and scans Git history and the production bundle with redacted Gitleaks output.

From `frontend/`, run `npm ci`, `npm run lint`, `npm run build`, and `npm run check:publication`. Use the deployed public frontend variables when verifying the production connection policy. For response-only controls such as `frame-ancestors` and `Permissions-Policy`, verify the actual hosting response. The meta policy does not set these headers.

## Staging and release checks

Use the [isolated staging stack and smoke check](staging.md) with synthetic records. Record results, including the status code and expected outcome, with tokens and personal data omitted.

- Check Cognito account recovery with a disposable account. Review admin MFA and verify the full sign-in flow before enabling it.
- Confirm gateway authorization, role isolation, supported browser origins, response headers, and credential-free access logs.
- Confirm throttling and CloudWatch alarm configuration. Private incident lists still scan the configured table.
- After release, perform a non-destructive smoke check of HTTPS, the publication policy, and the expected sign-in and read behavior.
