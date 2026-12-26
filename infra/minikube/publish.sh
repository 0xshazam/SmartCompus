#!/usr/bin/env bash
set -euo pipefail

export DOCKER_CONFIG
DOCKER_CONFIG=$(mktemp -d)
trap 'rm -rf "$DOCKER_CONFIG"' EXIT
printf '%s' "$REGISTRY_TOKEN" | docker login --username "$REGISTRY_USER" --password-stdin
for component in backend frontend; do
    image="$IMAGE_REPO:$component-$IMAGE_TAG"
    if [[ "$1" == main ]]; then
        docker tag "$image" "$IMAGE_REPO:$component-main"
        image="$IMAGE_REPO:$component-main"
    fi
    docker push "$image"
done
