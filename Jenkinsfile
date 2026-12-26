pipeline {
    agent any

    tools {
        nodejs 'NodeJS 22.16.0'
    }

    options {
        skipDefaultCheckout(true)
        disableConcurrentBuilds()
    }

    triggers {
        githubPush()
    }

    parameters {
        booleanParam(
            name: 'PUBLISH_IMAGES',
            defaultValue: true,
            description: 'Publier les images sur Docker Hub apres succes (main uniquement).'
        )

        booleanParam(
            name: 'DEPLOY_APPLICATION',
            defaultValue: false,
            description: 'Deployer SmartCampus automatiquement avec Ansible.'
        )
    }

    environment {
        IMAGE_REPO = 'docker.io/dgexter/smartcampus'

        SMARTCAMPUS_NETWORK_NAME = 'smartcampus-dev-delivery-net'

        SMARTCAMPUS_BASE_URL = 'http://smartcompus-delivery-frontend-1:80'
    }

    stages {

        // ==========================================
        // 1. Recuperation du code source
        // ==========================================

        stage('Checkout') {
            steps {
                script {
                    def revision = checkout scm
                    env.GIT_COMMIT = revision.GIT_COMMIT
                    env.GIT_BRANCH = revision.GIT_BRANCH
                    env.IMAGE_TAG = "sha-${revision.GIT_COMMIT.take(12)}"
                }

                sh 'git rev-parse HEAD'
            }
        }

        // ==========================================
        // 2. Tests automatises
        // ==========================================

        stage('Test') {
            steps {
                dir('backend') {
                    sh 'sh ./mvnw -B clean test'
                }
            }
        }

        // ==========================================
        // 3. Compilation de l'application
        // ==========================================

        stage('Build') {
            steps {
                dir('backend') {
                    sh 'sh ./mvnw -B package -DskipTests'
                }

                dir('frontend') {
                    sh 'npm ci'
                    sh 'npm test'
                    // URL relative : Nginx relaie /api/ vers le backend livré.
                    sh 'VITE_API_URL= npm run build'
                }
            }
        }

        // ==========================================
        // 4. Archivage des artefacts
        // ==========================================

        stage('Archive artifacts') {
            steps {
                archiveArtifacts(
                    artifacts: 'backend/target/*.jar,frontend/dist/**',
                    fingerprint: true
                )
            }
        }

        // ==========================================
        // 5. Construction des images Docker
        // ==========================================

        stage('Build images') {
            steps {
                sh '''
                    docker version
                    docker buildx version

                    docker buildx build --load \
                        --label "org.opencontainers.image.revision=$GIT_COMMIT" \
                        --tag "$IMAGE_REPO:backend-$IMAGE_TAG" \
                        backend

                    docker buildx build --load \
                        --label "org.opencontainers.image.revision=$GIT_COMMIT" \
                        --tag "$IMAGE_REPO:frontend-$IMAGE_TAG" \
                        frontend
                '''
            }
        }

        // ==========================================
        // 6. Publication sur Docker Hub
        // ==========================================

        stage('Publish images') {
            when {
                expression {
                    params.PUBLISH_IMAGES &&
                    env.GIT_BRANCH in ['origin/main', 'main']
                }
            }

            steps {
                withCredentials([
                    usernamePassword(
                        credentialsId: 'dockerhub-aymen',
                        usernameVariable: 'REGISTRY_USER',
                        passwordVariable: 'REGISTRY_TOKEN'
                    )
                ]) {
                    sh '''
                        set +x

                        DOCKER_CONFIG=$(mktemp -d)
                        export DOCKER_CONFIG

                        trap 'rm -rf "$DOCKER_CONFIG"' EXIT

                        printf '%s' "$REGISTRY_TOKEN" | \
                            docker login \
                            --username "$REGISTRY_USER" \
                            --password-stdin

                        docker push "$IMAGE_REPO:backend-$IMAGE_TAG"
                        docker push "$IMAGE_REPO:frontend-$IMAGE_TAG"

                        docker tag \
                            "$IMAGE_REPO:backend-$IMAGE_TAG" \
                            "$IMAGE_REPO:backend-main"

                        docker tag \
                            "$IMAGE_REPO:frontend-$IMAGE_TAG" \
                            "$IMAGE_REPO:frontend-main"

                        docker push "$IMAGE_REPO:backend-main"
                        docker push "$IMAGE_REPO:frontend-main"
                    '''
                }

                writeFile(
                    file: 'images.env',
                    text: "IMAGE_TAG=${env.IMAGE_TAG}\n"
                )

                archiveArtifacts(
                    artifacts: 'images.env,docker-compose.delivery.yml,.env.delivery.example',
                    fingerprint: true
                )
            }
        }

        // ==========================================
        // 7. Verification de l'infrastructure
        // ==========================================

        stage('Validate infrastructure') {
            when {
                expression {
                    params.DEPLOY_APPLICATION &&
                    params.PUBLISH_IMAGES &&
                    env.GIT_BRANCH in ['origin/main', 'main']
                }
            }

            steps {
                sh '''
                    echo "=== Verification Docker ==="
                    docker version
                    docker compose version

                    echo "=== Verification Ansible ==="
                    ansible --version
                    ansible-galaxy collection list

                    echo "=== Verification du reseau Terraform ==="
                    docker network inspect \
                        "$SMARTCAMPUS_NETWORK_NAME" > /dev/null

                    echo "=== Verification du script ==="
                    bash -n infra/deploy.sh

                    echo "Infrastructure validee"
                '''
            }
        }

        // ==========================================
        // 8. Deploiement continu avec Ansible
        // ==========================================

        stage('Deploy with Ansible') {
            when {
                expression {
                    params.DEPLOY_APPLICATION &&
                    params.PUBLISH_IMAGES &&
                    env.GIT_BRANCH in ['origin/main', 'main']
                }
            }

            steps {
                withCredentials([
                    string(
                        credentialsId: 'smartcampus-vault-password',
                        variable: 'VAULT_PASSWORD'
                    )
                ]) {
                    sh '''
                        set +x
                        umask 077

                        VAULT_PASSWORD_FILE=$(mktemp)
                        export VAULT_PASSWORD_FILE

                        trap 'rm -f "$VAULT_PASSWORD_FILE"' EXIT

                        printf '%s\\n' "$VAULT_PASSWORD" \
                            > "$VAULT_PASSWORD_FILE"

                        unset VAULT_PASSWORD

                        echo "=== Deploiement SmartCampus ==="

                        bash infra/deploy.sh
                    '''
                }
            }
        }

        // ==========================================
        // 9. Verification post-deploiement
        // ==========================================

        stage('Health checks') {
            when {
                expression {
                    params.DEPLOY_APPLICATION &&
                    params.PUBLISH_IMAGES &&
                    env.GIT_BRANCH in ['origin/main', 'main']
                }
            }

            steps {
                sh '''
                    echo "=== Verification du frontend ==="

                    curl -fsS \
                        --retry 5 \
                        --retry-delay 5 \
                        --max-time 10 \
                        "$SMARTCAMPUS_BASE_URL/" \
                        > /dev/null

                    echo "Frontend accessible"

                    echo "=== Verification du health check ==="

                    curl -fsS \
                        --retry 5 \
                        --retry-delay 5 \
                        --max-time 10 \
                        "$SMARTCAMPUS_BASE_URL/health"

                    echo ""

                    echo "=== Etat des conteneurs ==="

                    docker ps \
                        --filter "name=smartcompus-delivery" \
                        --format "table {{.Names}}\\t{{.Status}}\\t{{.Networks}}"

                    echo "=== Verification terminee ==="
                '''
            }
        }
    }

    // ==========================================
    // 10. Resultats du pipeline
    // ==========================================

    post {
        always {
            junit(
                testResults: 'backend/target/surefire-reports/*.xml',
                allowEmptyResults: true
            )
        }

        success {
            echo 'Pipeline SmartCampus termine avec succes.'
        }

        failure {
            echo 'Echec du pipeline SmartCampus. Consulter les logs.'
        }
    }
}