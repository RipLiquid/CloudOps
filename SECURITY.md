# Security Policy

This policy covers the CloudOps dashboard, sign-in flow, and incident API. See the [security review](docs/SECURITY_REVIEW.md) for the access rules, publishing controls, and staging checks.

## Report a vulnerability privately

If **Report a vulnerability** is available under [GitHub Security Advisories](https://github.com/RipLiquid/CloudOps/security/advisories), use it to send a private report. If the form is unavailable, contact [RipLiquid](https://github.com/RipLiquid) and ask for a private reporting channel before sharing details.

Include the affected page or endpoint, what you observed, the potential impact, and any relevant timestamps. Share only sanitized screenshots or logs. Keep tokens, passwords, real incident records, and personal information out of reports. Keep vulnerability details out of public issues and pull requests while maintainers investigate.

## Test with sample data

Use a local or authorized staging environment with disposable accounts and sample incident records for security testing. The live demo uses a shared account and is intended for sample data. Avoid traffic that could disrupt the service or affect other users' records.
