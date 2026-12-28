#!/usr/bin/env bash
set -euo pipefail
umask 077

tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
export REGCTL_CONFIG="$tmp/regctl.json"

case "$(uname -m)" in
    x86_64)
        binary=regctl-linux-amd64
        checksum=5d29de7d03b04b50e03d7504bf57430d0d0cb434ffa126989b09960f1b0180e4
        ;;
    aarch64)
        binary=regctl-linux-arm64
        checksum=e9fff169d2e659241f04d385306d1c2bf057d2e0de607367c9f7506c9787014d
        ;;
    *) printf 'Unsupported registry client architecture\n' >&2; exit 1 ;;
esac

regctl="$tmp/regctl"
curl -fsSL --retry 3 --connect-timeout 10 --max-time 90 \
    "https://github.com/regclient/regclient/releases/download/v0.12.0/$binary" -o "$regctl"
printf '%s  %s\n' "$checksum" "$regctl" | sha256sum -c -
chmod 0700 "$regctl"

# Send large layers in smaller requests through the Docker Desktop network.
"$regctl" registry set docker.io --blob-chunk 4194304 --blob-max 4194304
printf '%s' "$REGISTRY_TOKEN" | "$regctl" registry login docker.io --user "$REGISTRY_USER" --pass-stdin

source images.env
for component in $(cat build.txt); do
    tag_var="${component^^}_TAG"
    image="$IMAGE_REPO:$component-${!tag_var}"
    # A concurrent CI job may have finished while this job was waiting.
    if digest=$("$regctl" image digest "$image" 2>/dev/null); then
        printf '{"containerimage.digest":"%s"}\n' "$digest" > "azure-$component-image.json"
        continue
    fi
    archive="$tmp/$component.tar"
    docker buildx build --platform linux/amd64 --output "type=oci,dest=$archive" \
        --label "org.opencontainers.image.revision=$GIT_COMMIT" \
        --tag "$image" "$component"
    timeout 1200 "$regctl" image import "$image" "$archive"
    digest=$("$regctl" image digest "$image")
    printf '{"containerimage.digest":"%s"}\n' "$digest" > "azure-$component-image.json"
    rm -f "$archive"
done

# Only CI promotes the two moving aliases. Copy manifests within Docker Hub.
for component in $(cat promote.txt); do
    digest=$(python3 -c 'import json,sys; print(json.load(open(sys.argv[1]))["containerimage.digest"])' "azure-$component-image.json")
    "$regctl" image copy "$IMAGE_REPO@$digest" "$IMAGE_REPO:$component-main"
done
