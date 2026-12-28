"""Resolve the already published, versioned app images without downloading them."""
import json
import os
import re
import subprocess
import time
from urllib.error import HTTPError
from pathlib import Path
from urllib.parse import urlencode
from urllib.request import Request, urlopen

repository = os.environ["IMAGE_REPO"].removeprefix("docker.io/")
# The first verified release predates per-directory tags (Jenkins Azure #8).
baseline = {"backend": "c97943dfb92bee33b33c794c63d365d78d0d4150",
            "frontend": "430253670cb40ceb0ed7b917b9031fbae0a6741d"}


def image_tag(component):
    tree = subprocess.check_output(["git", "rev-parse", f"HEAD:{component}"], text=True).strip()
    if repository == "dgexter/smartcampus" and tree == baseline[component]:
        return "sha-d0820360c4f4"
    return "tree-" + tree



accept = "application/vnd.oci.image.index.v1+json,application/vnd.docker.distribution.manifest.list.v2+json,application/vnd.oci.image.manifest.v1+json,application/vnd.docker.distribution.manifest.v2+json"


def fetch(request):
    for attempt in range(5):
        try:
            with urlopen(request, timeout=20) as response:
                return response.headers, response.read()
        except HTTPError as error:
            if error.code < 500 or attempt == 4:
                raise
        except OSError:
            if attempt == 4:
                raise
        time.sleep(4 * (attempt + 1))


def digest(token, tag):
    request = Request(f"https://registry-1.docker.io/v2/{repository}/manifests/{tag}", method="HEAD",
                      headers={"Authorization": f"Bearer {token}", "Accept": accept})
    try:
        headers, _ = fetch(request)
    except HTTPError as error:
        if error.code == 404:
            return None
        raise
    value = headers.get("Docker-Content-Digest", "")
    if not re.fullmatch(r"sha256:[0-9a-f]{64}", value):
        raise RuntimeError(f"Missing or invalid digest for {tag}")
    return value


def plan(token, promote):
    tags, missing, aliases = [], [], []
    for component in ("backend", "frontend"):
        version = image_tag(component)
        tags.append(f"{component.upper()}_TAG={version}")
        tag = f"{component}-{version}"
        metadata = Path(f"azure-{component}-image.json")
        metadata.unlink(missing_ok=True)
        value = digest(token, tag)
        if value:
            metadata.write_text(json.dumps({"containerimage.digest": value}) + "\n")
            print(f"Reuse {tag}@{value}")
        else:
            missing.append(component)
            print(f"Build {tag}: absent from Docker Hub")
        if promote and (not value or digest(token, f"{component}-main") != value):
            aliases.append(component)
    Path("images.env").write_text("\n".join(tags) + "\n")
    Path("build.txt").write_text(" ".join(missing))
    Path("promote.txt").write_text(" ".join(aliases))


if __name__ == "__main__":
    query = urlencode({"service": "registry.docker.io", "scope": f"repository:{repository}:pull"})
    _, data = fetch(Request(f"https://auth.docker.io/token?{query}"))
    plan(json.loads(data)["token"], os.getenv("PROMOTE_MAIN") == "true")
