#!/usr/bin/env bash
set -euo pipefail

repository=$1
tag=$2
node=smartcampus-release
test "$(kubectl config current-context)" = "$node"
runtime=$(kubectl get node "$node" -o 'jsonpath={.status.nodeInfo.containerRuntimeVersion}')
if [[ "$runtime" != docker://* ]]; then
    echo "Le profil $node doit utiliser le moteur de conteneurs Docker." >&2
    exit 1
fi

# Le nœud Minikube a son propre moteur Docker.
docker image save "$repository:backend-$tag" "$repository:frontend-$tag" |
    docker exec -i "$node" docker image load
docker exec "$node" docker image inspect "$repository:backend-$tag" "$repository:frontend-$tag" \
    --format '{{.RepoTags}}'
