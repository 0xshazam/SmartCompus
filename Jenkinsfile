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
        string(name: 'AZURE_RELEASE_COMMIT', defaultValue: '', description: 'Commit déjà publié pour redéployer les mêmes sources applicatives.')
        booleanParam(name: 'DEPLOY_AZURE', defaultValue: false, description: 'Publier et déployer SmartCampus sur Azure K3s.')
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
                    if (params.DEPLOY_AZURE && params.DEPLOY_APPLICATION) {
                        error('Choisir une seule cible de déploiement.')
                    }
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
            when { expression { !params.DEPLOY_AZURE } }
            steps {
                sh '''
                    set -eu
                    docker buildx build --load --label "org.opencontainers.image.revision=$GIT_COMMIT" --tag "$IMAGE_REPO:backend-$IMAGE_TAG" backend
                    docker buildx build --load --label "org.opencontainers.image.revision=$GIT_COMMIT" --tag "$IMAGE_REPO:frontend-$IMAGE_TAG" frontend
                '''
            }
        }

        stage('Push Azure release to Docker Hub') {
            when { expression { params.DEPLOY_AZURE } }
            steps {
                script {
                    def publishedCommit = params.AZURE_RELEASE_COMMIT?.trim()
                    if (publishedCommit) {
                        if (!(publishedCommit ==~ /[a-f0-9]{12}/)) {
                            error('Saisir les 12 premiers caractères du commit publié.')
                        }
                        withEnv(["AZURE_RELEASE_COMMIT=${publishedCommit}"]) {
                            sh 'git merge-base --is-ancestor "$AZURE_RELEASE_COMMIT" HEAD && git diff --quiet "$AZURE_RELEASE_COMMIT" HEAD -- backend frontend'
                        }
                        env.IMAGE_TAG = 'sha-' + publishedCommit
                        sh 'python3 infra/azure/registry-digests.py'
                    } else {
                        withCredentials([usernamePassword(credentialsId: 'dockerhub-aymen',
                            usernameVariable: 'REGISTRY_USER', passwordVariable: 'REGISTRY_TOKEN')]) {
                            sh 'bash infra/azure/push.sh'
                        }
                    }
                }
            }
        }

        stage('Provision Azure and deploy K3s') {
            when { expression { params.DEPLOY_AZURE } }
            steps {
                withCredentials([
                    usernamePassword(credentialsId: 'smartcampus-azure-sp',
                        usernameVariable: 'ARM_CLIENT_ID', passwordVariable: 'ARM_CLIENT_SECRET'),
                    string(credentialsId: 'smartcampus-azure-tenant', variable: 'ARM_TENANT_ID'),
                    string(credentialsId: 'smartcampus-azure-subscription', variable: 'ARM_SUBSCRIPTION_ID'),
                    file(credentialsId: 'smartcampus-azure-settings', variable: 'AZURE_SETTINGS'),
                    sshUserPrivateKey(credentialsId: 'smartcampus-azure-ssh', keyFileVariable: 'AZURE_SSH_KEY'),
                    file(credentialsId: 'smartcampus-azure-vault', variable: 'AZURE_VAULT'),
                    string(credentialsId: 'smartcampus-azure-vault-password', variable: 'AZURE_VAULT_PASSWORD')
                ]) {
                    sh '''
                        set +x
                        set -eu
                        set -a
                        settings_file=$(mktemp)
                        trap 'rm -f "$settings_file"' EXIT
                        tr -d '\r' < "$AZURE_SETTINGS" > "$settings_file"
                        . "$settings_file"
                        rm -f "$settings_file"
                        trap - EXIT
                        set +a
                        bash infra/azure/provision.sh
                        bash infra/azure/deploy.sh
                        terraform -chdir=infra/terraform/azure output -raw app_url > azure-url.txt
                    '''
                }
            }
        }

        stage('Verify Azure HTTPS reservation') {
            when { expression { params.DEPLOY_AZURE } }
            steps {
                withCredentials([string(credentialsId: 'smartcampus-azure-demo-password',
                    variable: 'SMARTCAMPUS_SMOKE_PASSWORD')]) {
                    sh '''
                        set +x
                        set -eu
                        export SMARTCAMPUS_ORIGIN="$(cat azure-url.txt)"
                        python3 infra/minikube/smoke.py "$SMARTCAMPUS_ORIGIN" "$IMAGE_TAG" > azure-verification.json
                        cat azure-verification.json
                    '''
                }
                archiveArtifacts artifacts: 'azure-url.txt,azure-verification.json,azure-*-image.json'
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
                    !params.DEPLOY_AZURE && params.PUBLISH_IMAGES &&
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
                expression { !params.DEPLOY_AZURE && params.PUBLISH_IMAGES && env.GIT_BRANCH in ['origin/main', 'main'] }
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
