#!/usr/bin/env bash

set -euo pipefail

BASE_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"

export TF_VAR_docker_host="${TF_VAR_docker_host:-unix:///var/run/docker.sock}"

echo "=== 1. Récupération du réseau ==="

if [[ -n "${SMARTCAMPUS_NETWORK_NAME:-}" ]]; then

    NETWORK_NAME="$SMARTCAMPUS_NETWORK_NAME"

else

    cd "$BASE_DIR/terraform"

    terraform validate

    NETWORK_NAME="$(terraform output -raw delivery_network_name)"

fi

echo "=== 2. Vérification du réseau Docker ==="

docker network inspect "$NETWORK_NAME" > /dev/null

echo "Réseau : $NETWORK_NAME"

echo "=== 3. Génération des variables Ansible ==="

python3 -c '
import json, sys
print(json.dumps({
    "smartcampus_network_name": sys.argv[1]
}, indent=2))
' "$NETWORK_NAME" > "$BASE_DIR/ansible/terraform_vars.json"

echo "=== 4. Déploiement avec Ansible ==="

cd "$BASE_DIR/ansible"

export ANSIBLE_CONFIG="$PWD/ansible.cfg"

ARGS=(-e @terraform_vars.json)

if [[ -n "${SMARTCAMPUS_BASE_URL:-}" ]]; then
    ARGS+=(-e "smartcampus_base_url=$SMARTCAMPUS_BASE_URL")
fi

if [[ -n "${VAULT_PASSWORD_FILE:-}" ]]; then
    ARGS+=(--vault-password-file "$VAULT_PASSWORD_FILE")
else
    ARGS+=(--ask-vault-pass)
fi

ansible-playbook site.yml "${ARGS[@]}"

echo "=== Déploiement terminé avec succès ==="
