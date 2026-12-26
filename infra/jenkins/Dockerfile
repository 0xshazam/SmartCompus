FROM docker:28.3.3-cli AS docker-cli

FROM jenkins/jenkins:2.580.1-jdk21

USER root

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

USER jenkins
