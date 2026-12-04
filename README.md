# CloudOps

[![CI/CD](https://github.com/RipLiquid/CloudOps/actions/workflows/ci.yml/badge.svg)](https://github.com/RipLiquid/CloudOps/actions/workflows/ci.yml)

CloudOps is an incident dashboard for tracking severity, status, and ownership. It includes Light, Dark, and OLED Black themes.

## Try the demo

[Open CloudOps](https://ripliquid.github.io/CloudOps/) and sign in with the shared demo account.

```text
Username: cloudops-demo
Password: CloudOpsDemo!2026
```

Demo users can view and create incidents. Admins can also edit and delete them. Use sample data in the demo.

## How it works

React runs on GitHub Pages and signs in through Cognito. API Gateway routes requests to Spring Boot on AWS Lambda, with incidents stored in DynamoDB.

## Docs

- [Run locally](docs/development.md)
- [Developer docs](docs/README.md) for the API, Docker, deployment, and operations
- [Security policy](SECURITY.md)
