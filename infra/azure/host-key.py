"""Fetch the VM's SSH host key through Azure's authenticated control plane."""
import re
import sys
import time
from urllib.error import HTTPError
from urllib.parse import urlparse
from arm import access_token, request


def trusted_key(resource):
    token = access_token()
    url = f"https://management.azure.com{resource}/runCommand?api-version=2025-04-01"
    for attempt in range(18):
        try:
            status, headers, result = request(url, {
                "commandId": "RunShellScript",
                "script": ["cloud-init status --wait >/dev/null; cat /etc/ssh/ssh_host_ed25519_key.pub"],
            }, token)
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
        status, headers, result = request(location, None, token)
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
