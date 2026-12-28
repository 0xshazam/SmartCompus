"""Start or deallocate the existing SmartCampus VM, without running Terraform."""
import argparse
import json
import os
import time
from urllib.request import urlopen

from arm import access_token, request


def control(action, resource, token):
    target = {"START": "running", "PAUSE": "deallocated"}.get(action)
    operation = {"START": "start", "PAUSE": "deallocate"}.get(action)
    url = f"https://management.azure.com{resource}"
    version = "?api-version=2025-04-01"
    previous = None
    sent = False
    for _ in range(90):
        _, _, view = request(url + "/instanceView" + version, None, token)
        state = next(s["code"].split("/")[1] for s in view["statuses"]
                     if s["code"].startswith("PowerState/"))
        if previous != state:
            print(f"Azure VM: {state}", flush=True)
            previous = state
        if action == "STATUS" or state == target:
            return
        if not sent and state in ("deallocated", "stopped", "running"):
            request(f"{url}/{operation}{version}", {}, token)
            sent = True
        time.sleep(5)
    raise TimeoutError(f"VM did not reach {target}")


def wait_for_app(origin):
    for attempt in range(60):
        try:
            with urlopen(origin + "/health", timeout=6) as response:
                if response.read().strip() != b"ok":
                    raise ValueError("Frontend not ready")
            with urlopen(origin + "/api/health", timeout=6) as response:
                release = json.load(response)["release"]
            print(f"SmartCampus ready: {origin} (API {release})")
            return
        except (OSError, ValueError, KeyError):
            if attempt == 59:
                raise
            time.sleep(5)


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("action", choices=("START", "STATUS", "PAUSE"))
    parser.add_argument("--health", action="store_true")
    args = parser.parse_args()
    group = os.environ["TF_VAR_rg_name"]
    prefix = os.getenv("TF_VAR_prefix", "smartcampus")
    resource = (f"/subscriptions/{os.environ['ARM_SUBSCRIPTION_ID']}/resourceGroups/{group}"
                f"/providers/Microsoft.Compute/virtualMachines/vm-{prefix}")
    control(args.action, resource, access_token())
    if args.action == "START" and args.health:
        wait_for_app(f"https://{os.environ['TF_VAR_dns_label']}.{os.environ['TF_VAR_location']}.cloudapp.azure.com")
