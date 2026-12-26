FROM docker:28.3.3-cli AS docker-cli
FROM hashicorp/terraform:1.15.1 AS terraform-cli

FROM jenkins/jenkins:2.580.1-jdk21

USER root

# Outils de livraison Kubernetes
COPY --from=terraform-cli /bin/terraform /usr/local/bin/terraform
ARG KUBECTL_VERSION=v1.34.0
ARG TARGETARCH
RUN set -eu; \
    url="https://dl.k8s.io/release/$KUBECTL_VERSION/bin/linux/$TARGETARCH/kubectl"; \
    curl -fsSL "$url" -o /tmp/kubectl; \
    curl -fsSL "$url.sha256" -o /tmp/kubectl.sha256; \
    printf '%s  /tmp/kubectl\n' "$(cat /tmp/kubectl.sha256)" | sha256sum -c -; \
    install -m 0755 /tmp/kubectl /usr/local/bin/kubectl; \
    rm -f /tmp/kubectl /tmp/kubectl.sha256

# Docker CLI
COPY --from=docker-cli /usr/local/bin/docker /usr/local/bin/docker

# Docker Buildx
COPY --from=docker-cli /usr/local/libexec/docker/cli-plugins/docker-buildx /usr/local/libexec/docker/cli-plugins/docker-buildx

# Docker Compose V2
COPY --from=docker-cli /usr/local/libexec/docker/cli-plugins/docker-compose /usr/local/libexec/docker/cli-plugins/docker-compose

# Installation de Python
RUN apt-get update \
    && apt-get install -y --no-install-recommends \
        python3 \
        python3-pip \
        python3-venv \
    && rm -rf /var/lib/apt/lists/*

# Environnement Python dédié à Ansible
RUN python3 -m venv /opt/ansible \
    && /opt/ansible/bin/pip install --no-cache-dir ansible-core==2.20.1

ENV PATH="/opt/ansible/bin:${PATH}"

# Copier les collections téléchargées
COPY collections/ /tmp/ansible-collections/

# Installation hors ligne des collections
RUN cd /tmp/ansible-collections \
    && ansible-galaxy collection install \
        -r requirements.yml \
        --offline \
        -p /usr/share/ansible/collections \
    && rm -rf /tmp/ansible-collections

# Fournisseur lu depuis le miroir local et vérifié par le fichier de verrouillage Terraform.
ARG KUBERNETES_PROVIDER_VERSION=2.38.0
RUN set -eu; \
    mirror=/opt/terraform/providers/registry.terraform.io/hashicorp/kubernetes; \
    package="terraform-provider-kubernetes_${KUBERNETES_PROVIDER_VERSION}_linux_${TARGETARCH}.zip"; \
    mkdir -p "$mirror"; \
    curl -fsSL --retry 3 "https://releases.hashicorp.com/terraform-provider-kubernetes/$KUBERNETES_PROVIDER_VERSION/$package" -o "$mirror/$package"

USER jenkins
