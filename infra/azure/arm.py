"""Small Azure Resource Manager client shared by the VM and SSH checks."""
import json
import os
import re
from urllib.parse import urlencode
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


def access_token():
    tenant = os.environ["ARM_TENANT_ID"]
    if not re.fullmatch(r"[0-9a-f-]{36}", tenant):
        raise ValueError("Invalid Azure tenant ID.")
    _, _, credentials = request(f"https://login.microsoftonline.com/{tenant}/oauth2/v2.0/token", {
        "client_id": os.environ["ARM_CLIENT_ID"],
        "client_secret": os.environ["ARM_CLIENT_SECRET"],
        "grant_type": "client_credentials",
        "scope": "https://management.azure.com/.default",
    })
    return credentials["access_token"]
