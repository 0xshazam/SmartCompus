pipeline {
    agent any
    tools { nodejs 'NodeJS 22.16.0' }
    options {
        skipDefaultCheckout(true)
        disableConcurrentBuilds()
    }
    triggers { githubPush() }

    parameters {
        booleanParam(name: 'PUBLISH_IMAGES', defaultValue: true, description: 'Publier les images sur Docker Hub.')
        booleanParam(name: 'DEPLOY_APPLICATION', defaultValue: false, description: 'Déployer et vérifier SmartCampus dans Minikube.')
    }

    environment {
        IMAGE_REPO = 'docker.io/dgexter/smartcampus'
        KUBECONFIG = '/run/smartcampus/kubeconfig'
        SMARTCAMPUS_STATE_DIR = '/var/jenkins_home/smartcampus-infra'
    }

    stages {
        stage('Checkout') {
            steps {
                script {
                    def revision = checkout scm
                    env.GIT_COMMIT = revision.GIT_COMMIT
                    env.GIT_BRANCH = revision.GIT_BRANCH
                    env.IMAGE_TAG = 'sha-' + revision.GIT_COMMIT.take(12)
                }
            }
        }

        stage('Test and build') {
            steps {
                dir('backend') {
                    sh 'sh ./mvnw -B clean verify'
                }
                dir('frontend') {
                    sh 'npm ci && npm test && VITE_API_URL= npm run build'
                }
                archiveArtifacts artifacts: 'backend/target/*.jar,frontend/dist/**', fingerprint: true
            }
        }

        stage('Build images') {
            steps {
                sh '''
                    set -eu
                    docker buildx build --load --label "org.opencontainers.image.revision=$GIT_COMMIT" --tag "$IMAGE_REPO:backend-$IMAGE_TAG" backend
                    docker buildx build --load --label "org.opencontainers.image.revision=$GIT_COMMIT" --tag "$IMAGE_REPO:frontend-$IMAGE_TAG" frontend
                '''
            }
        }

        stage('Load images into Minikube') {
            when { expression { params.DEPLOY_APPLICATION } }
            steps {
                sh 'bash infra/minikube/load-images.sh "$IMAGE_REPO" "$IMAGE_TAG"'
            }
        }

        stage('Provision Kubernetes with Terraform') {
            when { expression { params.DEPLOY_APPLICATION } }
            steps {
                sh '''
                    set -eu
                    umask 077
                    mkdir -p "$SMARTCAMPUS_STATE_DIR"
                    test "$(kubectl config current-context)" = smartcampus-release
                    export TF_CLI_CONFIG_FILE="$PWD/infra/terraform/minikube/jenkins.tfrc"
                    terraform -chdir=infra/terraform/minikube init -input=false -lockfile=readonly -reconfigure -backend-config="path=$SMARTCAMPUS_STATE_DIR/terraform.tfstate"
                    terraform -chdir=infra/terraform/minikube validate
                    terraform -chdir=infra/terraform/minikube plan -input=false -var="kubeconfig=$KUBECONFIG" -out="$SMARTCAMPUS_STATE_DIR/smartcampus.tfplan"
                    terraform -chdir=infra/terraform/minikube apply -input=false "$SMARTCAMPUS_STATE_DIR/smartcampus.tfplan"
                '''
            }
        }

        stage('Deploy to Minikube with Ansible') {
            when { expression { params.DEPLOY_APPLICATION } }
            steps {
                withCredentials([
                    file(credentialsId: 'smartcampus-minikube-vault', variable: 'VAULT_FILE'),
                    string(credentialsId: 'smartcampus-minikube-vault-password', variable: 'VAULT_PASSWORD')
                ]) {
                    sh '''
                        set +x
                        set -eu
                        umask 077
                        password_file=$(mktemp)
                        trap 'rm -f "$password_file"' EXIT
                        printf '%s\\n' "$VAULT_PASSWORD" > "$password_file"
                        unset VAULT_PASSWORD
                        namespace=$(terraform -chdir=infra/terraform/minikube output -raw namespace)
                        claim=$(terraform -chdir=infra/terraform/minikube output -raw mysql_claim)
                        ansible-playbook -i localhost, infra/ansible/minikube.yml --vault-password-file "$password_file" -e "vault_file=$VAULT_FILE release_namespace=$namespace mysql_claim=$claim" -e "release_repository=$IMAGE_REPO release_tag=$IMAGE_TAG"
                    '''
                }
            }
        }

        stage('Verify reservation flow') {
            when { expression { params.DEPLOY_APPLICATION } }
            steps {
                withCredentials([string(credentialsId: 'smartcampus-demo-password',
                    variable: 'SMARTCAMPUS_SMOKE_PASSWORD')]) {
                    sh 'bash infra/minikube/verify.sh "$IMAGE_REPO" "$IMAGE_TAG"'
                }
                archiveArtifacts artifacts: 'minikube-verification.json'
            }
        }

        stage('Publish versioned images') {
            when {
                expression {
                    params.PUBLISH_IMAGES &&
                        (params.DEPLOY_APPLICATION || env.GIT_BRANCH in ['origin/main', 'main'])
                }
            }
            steps {
                withCredentials([usernamePassword(credentialsId: 'dockerhub-aymen',
                    usernameVariable: 'REGISTRY_USER', passwordVariable: 'REGISTRY_TOKEN')]) {
                    sh 'bash infra/minikube/publish.sh versioned'
                }
            }
        }

        stage('Update Docker Hub main tags') {
            when {
                expression { params.PUBLISH_IMAGES && env.GIT_BRANCH in ['origin/main', 'main'] }
            }
            steps {
                withCredentials([usernamePassword(credentialsId: 'dockerhub-aymen',
                    usernameVariable: 'REGISTRY_USER', passwordVariable: 'REGISTRY_TOKEN')]) {
                    sh 'bash infra/minikube/publish.sh main'
                }
                writeFile file: 'images.env', text: 'IMAGE_TAG=' + env.IMAGE_TAG + '\n'
                archiveArtifacts artifacts: 'images.env,docker-compose.delivery.yml,.env.delivery.example', fingerprint: true
            }
        }
    }

    post {
        always {
            junit testResults: 'backend/target/surefire-reports/*.xml', allowEmptyResults: true
        }
    }
}
