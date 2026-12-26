"""Fetch the VM's SSH host key through Azure's authenticated control plane."""
import json
import os
import re
import sys
import time
from urllib.error import HTTPError
from urllib.parse import urlencode, urlparse
from urllib.request import Request, urlopen


def request(url, fields, token=None):
    headers = {}
    if token:
        headers["Authorization"] = f"Bearer {token}"
    data = None
    if fields is not None:
        if token:
            headers["Content-Type"] = "application/json"
            data = json.dumps(fields).encode()
        else:
            data = urlencode(fields).encode()
    with urlopen(Request(url, data=data, headers=headers), timeout=30) as response:
        body = response.read()
        return response.status, response.headers, json.loads(body) if body else {}


def trusted_key(resource):
    tenant = os.environ["ARM_TENANT_ID"]
    if not re.fullmatch(r"[0-9a-f-]{36}", tenant):
        raise ValueError("Invalid Azure tenant ID.")
    _, _, credentials = request(f"https://login.microsoftonline.com/{tenant}/oauth2/v2.0/token", {
        "client_id": os.environ["ARM_CLIENT_ID"],
        "client_secret": os.environ["ARM_CLIENT_SECRET"],
        "grant_type": "client_credentials",
        "scope": "https://management.azure.com/.default",
    })
    access_token = credentials["access_token"]
    url = f"https://management.azure.com{resource}/runCommand?api-version=2025-04-01"
    for attempt in range(18):
        try:
            status, headers, result = request(url, {
                "commandId": "RunShellScript",
                "script": ["cloud-init status --wait >/dev/null; cat /etc/ssh/ssh_host_ed25519_key.pub"],
            }, access_token)
            break
        except HTTPError as error:
            if error.code not in (409, 429, 500, 503) or attempt == 17:
                raise
            time.sleep(10)
    for _ in range(45):
        if status != 202:
            break
        location = headers["Location"]
        parsed = urlparse(location)
        if parsed.scheme != "https" or parsed.hostname != "management.azure.com":
            raise RuntimeError("Unexpected Azure polling endpoint.")
        time.sleep(int(headers.get("Retry-After", 5)))
        status, headers, result = request(location, None, access_token)
    for entry in result.get("value", []):
        match = re.search(r"(?m)^ssh-ed25519 [A-Za-z0-9+/=]+", entry.get("message", ""))
        if match:
            return match.group(0)
    raise RuntimeError("Azure Run Command did not return the VM SSH host key.")


if __name__ == "__main__":
    try:
        print(sys.argv[2], trusted_key(sys.argv[1]))
    except Exception as error:
        sys.exit(f"Unable to verify the VM SSH host key through Azure: {error}")
