# CloudOps security review

CloudOps uses Cognito for sign-in, API Gateway and Spring Security for API authorization, and DynamoDB for incidents. The app uses the same role rules in all display themes. The public demo account is shared, so a demo session is unsuitable for personal or sensitive data.

## Incident access

| Principal | Read | Create | Edit | Delete |
| --- | --- | --- | --- | --- |
| No valid access token | 401 | 401 | 401 | 401 |
| Valid token with neither incident group | 403 | 403 | 403 | 403 |
| `DemoUsers` | Allowed | Allowed | 403 | 403 |
| `Admins` | Allowed | Allowed | Allowed | Allowed |

Spring validates the signature, issuer, expiry, `token_use=access`, and app client before applying the group rules. If you use a different Cognito app client, configure `CLOUDOPS_SECURITY_COGNITO_CLIENT_ID` on the backend as well as `VITE_COGNITO_CLIENT_ID` on the frontend. Keep the API Gateway authorizer aligned with the chosen pool and client.

The API limits titles to 160 characters, descriptions to 4,000, and owners to 100. The form mirrors those limits. The backend still enforces its own limits for direct API requests and returns a generic validation error without echoing submitted values.

## Publication

Only the checked Vite `frontend/dist` output is published. The build sets a meta Content Security Policy that allows connections to the configured Cognito region and API origin and allows same-origin scripts and styles. The entry script and stylesheet carry SHA-384 integrity attributes. CI checks the published files, runs an npm advisory audit, and scans Git history and the production bundle with redacted Gitleaks output.

From `frontend/`, run `npm ci`, `npm run lint`, `npm run build`, and `npm run check:publication`. Use the deployed public frontend variables when verifying the production connection policy. For response-only controls such as `frame-ancestors` and `Permissions-Policy`, verify the actual hosting response. The meta policy does not set these headers.

## Staging and release checks

Use a staging user pool and incident table with synthetic records. Record results, including the status code and expected outcome, with tokens and personal data omitted.

- Review the demo write policy before changing production data access. If the public demo retains Create, decide which data it can see, how many writes it can make, and how sample records are cleared.
- Check Cognito failed-sign-in lockout and recovery with a disposable account and a bounded attempt count. Review admin MFA and verify the full sign-in flow before enabling it.
- Confirm gateway authorization and the role matrix with staging accounts. Exercise denied operations, expired tokens, and access for known staging incident IDs. Validate allowed browser origins, the actual staging response headers, and credential-free logs.
- Review route throttling and CloudWatch alerts using controlled staging traffic. Check repeated submissions and large incident lists. The current repository still scans the table on list requests. Evaluate pagination with the dashboard counters and select limits with representative data.
- After release, perform a non-destructive smoke check of HTTPS, the publication policy, and the expected sign-in and read behavior.
