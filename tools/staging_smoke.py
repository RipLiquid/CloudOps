"""Check a CloudOps staging stack with disposable admin and demo accounts."""

import argparse
import getpass
import json
import os
import re
import subprocess
from urllib.error import HTTPError
from urllib.request import Request, urlopen
from uuid import uuid4


def aws_json(region, *args):
    result = subprocess.run(
        ["aws", *args, "--region", region, "--output", "json", "--no-cli-pager"],
        check=True, capture_output=True, text=True,
    )
    return json.loads(result.stdout)


def require(condition, message):
    if not condition:
        raise ValueError(message)


def json_request(url, method, expected, headers=None, body=None):
    request = Request(url, method=method, headers=headers or {},
                      data=json.dumps(body).encode() if body is not None else None)
    try:
        with urlopen(request, timeout=30) as response:
            status = response.status
            raw = response.read()
    except HTTPError as response:
        status = response.code
        raw = b""

    require(status == expected, f"{method} {url} returned {status}, expected {expected}.")
    return json.loads(raw) if raw else None


def sign_in(region, client_id, role):
    username = os.environ.get(f"CLOUDOPS_{role}_USERNAME") or input(f"Staging {role.lower()} username: ")
    password = os.environ.get(f"CLOUDOPS_{role}_PASSWORD") or getpass.getpass(f"Staging {role.lower()} password: ")
    result = json_request(
        f"https://cognito-idp.{region}.amazonaws.com/", "POST", 200,
        {"Content-Type": "application/x-amz-json-1.1", "X-Amz-Target": "AWSCognitoIdentityProviderService.InitiateAuth"},
        {"AuthFlow": "USER_PASSWORD_AUTH", "ClientId": client_id,
         "AuthParameters": {"USERNAME": username, "PASSWORD": password}},
    )
    require("AuthenticationResult" in result, f"Complete the {role.lower()} account challenge and retry.")
    return result["AuthenticationResult"]


def verify_incidents(api_url, admin_token, demo_token, admin_id_token):
    def call(method, expected, token=None, incident_id=None, body=None):
        path = "/api/incidents" + ("/" + incident_id if incident_id else "")
        headers = {"Authorization": "Bearer " + token} if token else {}
        if body is not None:
            headers["Content-Type"] = "application/json"
        return json_request(api_url + path, method, expected, headers, body)

    def incident_ids(token):
        return {entry["id"] for entry in call("GET", 200, token)}

    sample = {
        "title": "Staging sample " + uuid4().hex[:8],
        "description": "Synthetic incident for the CloudOps smoke check.",
        "severity": "LOW",
        "status": "OPEN",
        "owner": "Staging",
    }
    call("GET", 401)
    call("GET", 401, admin_id_token)
    require("demo-sample-backup" in incident_ids(demo_token), "Seeded demo incident is missing.")

    admin_incident = call("POST", 201, admin_token, body=sample)
    admin_id = admin_incident["id"]
    try:
        require(admin_id in incident_ids(admin_token), "Admin incident is missing from admin list.")
        require(admin_id not in incident_ids(demo_token), "Admin incident appeared in the demo list.")
        call("GET", 404, demo_token, admin_id)

        demo_id = call("POST", 201, demo_token, body=sample)["id"]
        require(demo_id in incident_ids(demo_token), "New sample is missing from the demo list.")
        require(demo_id not in incident_ids(admin_token), "Demo incident appeared in the admin list.")
        call("GET", 200, demo_token, demo_id)
        call("GET", 404, admin_token, demo_id)
        call("PUT", 403, demo_token, demo_id, sample)
        call("DELETE", 403, demo_token, demo_id)

        update = {**sample, "status": "RESOLVED", "severity": "HIGH"}
        call("PUT", 200, admin_token, admin_id, update)
        activity = call("GET", 200, admin_token, admin_id)["activity"]
        require([event["type"] for event in activity] == ["CREATED", "STATUS_CHANGED", "SEVERITY_CHANGED"],
                "Incident history did not persist creation, status and severity changes.")
        require(activity[1]["from"] == "OPEN" and activity[1]["to"] == "RESOLVED",
                "Incident history did not record resolution.")
    finally:
        call("DELETE", 204, admin_token, admin_id)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--stack", default="cloudops-staging")
    parser.add_argument("--region", default="ca-central-1")
    args = parser.parse_args()
    require(args.stack.startswith("cloudops-staging"), "Choose a stack named cloudops-staging or cloudops-staging-…")
    require(re.fullmatch(r"[a-z]+(?:-[a-z]+)+-[0-9]+", args.region), "Invalid AWS region.")

    stack = aws_json(args.region, "cloudformation", "describe-stacks", "--stack-name", args.stack)["Stacks"][0]
    outputs = {entry["OutputKey"]: entry["OutputValue"] for entry in stack["Outputs"]}
    require(outputs["Environment"] == "staging", "Expected the dedicated staging stack.")
    expected_url = f"https://{outputs['ApiId']}.execute-api.{args.region}.amazonaws.com/staging"
    require(outputs["ApiUrl"] == expected_url, "API endpoint must belong to this stack's staging API.")

    stage = aws_json(args.region, "apigatewayv2", "get-stage",
                     "--api-id", outputs["ApiId"], "--stage-name", "staging")
    create_route = stage["RouteSettings"]["POST /api/incidents"]
    require(create_route["ThrottlingRateLimit"] == 2 and create_route["ThrottlingBurstLimit"] == 5,
            "Staging create throttling does not match the template.")
    require(stage["AccessLogSettings"]["DestinationArn"], "Staging access logs are not configured.")
    alarms = aws_json(args.region, "cloudwatch", "describe-alarms",
                      "--alarm-names", outputs["TooManyRequestsAlarmName"])["MetricAlarms"]
    require(len(alarms) == 1 and alarms[0]["MetricName"] == "TooManyRequests",
            "Staging CloudWatch 429 alarm is missing.")
    ttl = aws_json(args.region, "dynamodb", "describe-time-to-live",
                   "--table-name", outputs["DemoTableName"])["TimeToLiveDescription"]
    require(ttl.get("AttributeName") == "expiresAt" and ttl["TimeToLiveStatus"] in {"ENABLING", "ENABLED"},
            "Staging demo expiry is not configured.")

    admin = sign_in(args.region, outputs["UserPoolClientId"], "ADMIN")
    demo = sign_in(args.region, outputs["UserPoolClientId"], "DEMO")
    verify_incidents(expected_url, admin["AccessToken"], demo["AccessToken"], admin["IdToken"])
    print("Staging role isolation, incident history, TTL, throttle settings and alarm configuration passed.")


if __name__ == "__main__":
    main()
