#!/usr/bin/env bash
set -euo pipefail
umask 077
stack=infra/terraform/azure
plan=$(mktemp)
trap 'rm -f "$plan"' EXIT

export TF_VAR_admin_source_cidr
TF_VAR_admin_source_cidr="$(curl -fsS --retry 3 --retry-all-errors --max-time 12 https://api.ipify.org)/32"
export TF_VAR_ssh_public_key
TF_VAR_ssh_public_key=$(ssh-keygen -y -f "$AZURE_SSH_KEY")

# Docker Desktop can temporarily lose DNS. Retry reads, never replay an apply.
retry_read() {
    local delay
    for delay in 3 10; do
        if "$@"; then return 0; fi
        sleep "$delay"
    done
    "$@"
}

retry_read terraform -chdir="$stack" init -input=false -lockfile=readonly -reconfigure \
    -backend-config="resource_group_name=$AZURE_STATE_RESOURCE_GROUP" \
    -backend-config="storage_account_name=$AZURE_STATE_STORAGE" \
    -backend-config=container_name=tfstate \
    -backend-config=key=smartcampus.azure.tfstate
terraform -chdir="$stack" validate
if [[ ${1:-} == PLAN_DESTROY ]]; then
    retry_read terraform -chdir="$stack" plan -input=false -destroy
    exit 0
fi
retry_read terraform -chdir="$stack" plan -input=false -out="$plan"
# MySQL uses local storage. Never replace the VM during an ordinary deploy.
terraform -chdir="$stack" show -json "$plan" | python3 -c '
import json, sys
for change in json.load(sys.stdin).get("resource_changes", []):
    if "delete" in change["change"]["actions"]:
        sys.exit("Refusing to delete or replace " + change["address"])
'
terraform -chdir="$stack" apply -input=false "$plan"
