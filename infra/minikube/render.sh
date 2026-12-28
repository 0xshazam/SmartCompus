#!/usr/bin/env bash
set -euo pipefail

repository=$1
tag=$2
namespace=$3
claim=$4
backend_digest=${5:-}
frontend_digest=${6:-}
root=$(cd "$(dirname "$0")/../.." && pwd)

# Render from a fresh copy so the workspace and Git manifests stay untouched.
staging=$(mktemp -d)
trap 'rm -rf "$staging"' EXIT
mkdir -p "$staging/backend"
cp "$root/k8s/kustomization.yaml" "$root/k8s/deployment.yaml" "$root/k8s/service.yaml" "$root/k8s/mysql.yaml" "$staging/backend/"
cp "$root"/k8s/release/*.yaml "$staging/"
cd "$staging"
cat > kustomization.yaml <<EOF
apiVersion: kustomize.config.k8s.io/v1beta1
kind: Kustomization
namespace: $namespace
resources:
  - backend
  - frontend.yaml
patches:
  - path: backend.yaml
    target:
      kind: Deployment
      name: smartcampus
  - path: mysql-storage.yaml
    target:
      kind: StatefulSet
      name: mysql
  - target:
      kind: StatefulSet
      name: mysql
    patch: |-
      - op: replace
        path: /spec/template/spec/volumes/0/persistentVolumeClaim/claimName
        value: $claim
images:
  - name: docker.io/dgexter/smartcampus
    newName: $repository
    newTag: backend-$tag
  - name: smartcampus-frontend
    newName: $repository
    newTag: frontend-${7:-$tag}
EOF
if [[ -n "$backend_digest" && -n "$frontend_digest" ]]; then
    # Pin the Azure rollout to the two manifests selected by this Jenkins build.
    sed -i "/newTag: backend-/a\    digest: $backend_digest" kustomization.yaml
    sed -i "/newTag: frontend-/a\    digest: $frontend_digest" kustomization.yaml
fi
kubectl apply --server-side --field-manager=smartcampus-release -k .
