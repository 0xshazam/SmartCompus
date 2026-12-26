#!/usr/bin/env bash
set -euo pipefail

repository=$1
tag=$2
namespace=smartcampus
backend=$(kubectl -n "$namespace" get deployment smartcampus -o 'jsonpath={.spec.template.spec.containers[0].image}')
frontend=$(kubectl -n "$namespace" get deployment smartcampus-frontend -o 'jsonpath={.spec.template.spec.containers[0].image}')
test "$backend" = "$repository:backend-$tag"
test "$frontend" = "$repository:frontend-$tag"

log=$(mktemp)
kubectl -n "$namespace" port-forward service/smartcampus-frontend 13001:80 >"$log" 2>&1 &
forward=$!
trap 'kill "$forward" 2>/dev/null || true; rm -f "$log"' EXIT
for attempt in $(seq 1 30); do
    if grep -q 'Forwarding from 127.0.0.1:13001' "$log"; then
        python3 infra/minikube/smoke.py http://127.0.0.1:13001 "$tag" > minikube-verification.json
        cat minikube-verification.json
        exit 0
    fi
    if ! kill -0 "$forward" 2>/dev/null; then
        break
    fi
    sleep 1
done
cat "$log" >&2
exit 1
