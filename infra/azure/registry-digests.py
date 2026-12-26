"""Resolve the already published, versioned app images without downloading them."""
import json
import os
import time
from pathlib import Path
from urllib.parse import urlencode
from urllib.request import Request, urlopen

repository = "dgexter/smartcampus"
accept = "application/vnd.oci.image.index.v1+json,application/vnd.docker.distribution.manifest.list.v2+json,application/vnd.oci.image.manifest.v1+json,application/vnd.docker.distribution.manifest.v2+json"


def fetch(request):
    for attempt in range(5):
        try:
            with urlopen(request, timeout=20) as response:
                return response.headers, response.read()
        except OSError:
            if attempt == 4:
                raise
            time.sleep(4 * (attempt + 1))


def main():
    query = urlencode({"service": "registry.docker.io", "scope": f"repository:{repository}:pull"})
    _, data = fetch(Request(f"https://auth.docker.io/token?{query}"))
    token = json.loads(data)["token"]
    for component in ("backend", "frontend"):
        tag = f"{component}-{os.environ['IMAGE_TAG']}"
        request = Request(f"https://registry-1.docker.io/v2/{repository}/manifests/{tag}", method="HEAD",
                          headers={"Authorization": f"Bearer {token}", "Accept": accept})
        headers, _ = fetch(request)
        digest = headers["Docker-Content-Digest"]
        if not digest or not digest.startswith("sha256:"):
            raise RuntimeError(f"No manifest digest returned for {tag}")
        Path(f"azure-{component}-image.json").write_text(json.dumps({"containerimage.digest": digest}) + "\n")
        print(f"Using {repository}:{tag}@{digest}")


if __name__ == "__main__":
    main()
