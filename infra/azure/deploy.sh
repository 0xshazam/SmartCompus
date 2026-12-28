#!/usr/bin/env bash
set -euo pipefail
umask 077
stack=infra/terraform/azure
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
hostname=$(terraform -chdir="$stack" output -raw hostname)
vm_ip=$(terraform -chdir="$stack" output -raw vm_ip)
vm_id=$(terraform -chdir="$stack" output -raw vm_id)
ssh_user=$(terraform -chdir="$stack" output -raw ssh_user)
backend_digest=$(python3 -c 'import json; print(json.load(open("azure-backend-image.json"))["containerimage.digest"])')
frontend_digest=$(python3 -c 'import json; print(json.load(open("azure-frontend-image.json"))["containerimage.digest"])')

python3 infra/azure/host-key.py "$vm_id" "$vm_ip" > "$tmp/known_hosts"
export ANSIBLE_SSH_COMMON_ARGS="-o UserKnownHostsFile=$tmp/known_hosts -o StrictHostKeyChecking=yes"
printf '%s\n' "$AZURE_VAULT_PASSWORD" > "$tmp/vault-password"
unset AZURE_VAULT_PASSWORD
printf '[smartcampus]\n%s ansible_user=%s\n' "$vm_ip" "$ssh_user" > "$tmp/inventory.ini"
ansible-playbook -i "$tmp/inventory.ini" --private-key "$AZURE_SSH_KEY" \
    --vault-password-file "$tmp/vault-password" infra/ansible/azure.yml \
    -e "vault_file=$AZURE_VAULT release_repository=$IMAGE_REPO release_tag=$BACKEND_TAG frontend_tag=$FRONTEND_TAG" \
    -e "backend_digest=$backend_digest frontend_digest=$frontend_digest" \
    -e "smartcampus_hostname=$hostname k3s_version=$K3S_VERSION"
