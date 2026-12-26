#!/usr/bin/env bash
set -euo pipefail

export DOCKER_CONFIG
DOCKER_CONFIG=$(mktemp -d)
trap 'rm -rf "$DOCKER_CONFIG"' EXIT
printf '%s' "$REGISTRY_TOKEN" | docker login --username "$REGISTRY_USER" --password-stdin

for component in backend frontend; do
    docker buildx build --output type=registry,store=false --platform linux/amd64 \
        --label "org.opencontainers.image.revision=$GIT_COMMIT" \
        --metadata-file "azure-$component-image.json" \
        --tag "$IMAGE_REPO:$component-$IMAGE_TAG" "$component"
done
