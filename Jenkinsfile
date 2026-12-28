pipeline {
    agent any
    options {
        skipDefaultCheckout(true)
        disableConcurrentBuilds()
    }
    triggers { githubPush() }

    parameters {
        booleanParam(name: 'PUBLISH_IMAGES', defaultValue: true, description: 'CI sur main uniquement : publier les versions et actualiser les alias main. DEPLOY gère ses images automatiquement.')
        choice(name: 'AZURE_ACTION', choices: ['NONE', 'DEPLOY', 'START', 'STATUS', 'PAUSE', 'PLAN_DESTROY'],
               description: 'DEPLOY livre sur K3s. START reprend la VM. PAUSE la désalloue. PLAN_DESTROY affiche uniquement le plan.')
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
                    if (currentBuild.getBuildCauses('com.cloudbees.jenkins.GitHubPushCause') && env.JOB_BASE_NAME in ['smartcampus-azure', 'smartcampus-release']) {
                        env.ACTION = 'SKIP'
                        currentBuild.description = 'Webhook traité par smartcampus-ci'
                        return
                    }
                    // First execution after upgrading an existing parameterized job.
                    env.ACTION = params.DEPLOY_AZURE ? 'DEPLOY' : (params.AZURE_ACTION ?: 'NONE')
                    def main = env.GIT_BRANCH in ['origin/main', 'main']
                    if (env.ACTION != 'NONE' && (!main || params.DEPLOY_APPLICATION)) {
                        error('Azure exige main et une seule cible de déploiement.')
                    }
                    env.PROMOTE_MAIN = (main && params.PUBLISH_IMAGES && env.ACTION == 'NONE').toString()
                    currentBuild.description = env.ACTION == 'NONE' ? env.IMAGE_TAG : env.ACTION
                }
            }
        }

        stage('Test and build') {
            when { expression { env.ACTION in ['NONE', 'DEPLOY'] } }
            tools { nodejs 'NodeJS 22.16.0' }
            steps {
                sh 'python3 -m unittest discover -s infra/azure'
                dir('backend') {
                    sh 'sh ./mvnw -B clean verify'
                }
                dir('frontend') {
                    sh 'npm ci && npm test && VITE_API_URL= npm run build'
                }
                archiveArtifacts artifacts: 'backend/target/*.jar,frontend/dist/**', fingerprint: true
            }
            post {
                always {
                    junit testResults: 'backend/target/surefire-reports/*.xml', allowEmptyResults: true
                }
            }
        }

        stage('Local images for Minikube') {
            when { expression { env.ACTION == 'NONE' && params.DEPLOY_APPLICATION } }
            steps {
                sh '''
                    set -eu
                    for component in backend frontend; do
                        tree=$(git rev-parse "HEAD:$component")
                        cached="$IMAGE_REPO:$component-tree-$tree"
                        if ! docker image inspect "$cached" >/dev/null 2>&1; then
                            docker buildx build --load --label "org.opencontainers.image.revision=$GIT_COMMIT" --tag "$cached" "$component"
                        fi
                        docker tag "$cached" "$IMAGE_REPO:$component-$IMAGE_TAG"
                    done
                '''
            }
        }

        stage('Load images into Minikube') {
            when { expression { env.ACTION == 'NONE' && params.DEPLOY_APPLICATION } }
            steps {
                sh 'bash infra/minikube/load-images.sh "$IMAGE_REPO" "$IMAGE_TAG"'
            }
        }

        stage('Provision Kubernetes with Terraform') {
            when { expression { env.ACTION == 'NONE' && params.DEPLOY_APPLICATION } }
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
            when { expression { env.ACTION == 'NONE' && params.DEPLOY_APPLICATION } }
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
            when { expression { env.ACTION == 'NONE' && params.DEPLOY_APPLICATION } }
            steps {
                withCredentials([string(credentialsId: 'smartcampus-demo-password',
                    variable: 'SMARTCAMPUS_SMOKE_PASSWORD')]) {
                    sh 'bash infra/minikube/verify.sh "$IMAGE_REPO" "$IMAGE_TAG"'
                }
                archiveArtifacts artifacts: 'minikube-verification.json'
            }
        }

        stage('Resolve Docker Hub images') {
            when { expression { env.ACTION == 'DEPLOY' || env.PROMOTE_MAIN == 'true' } }
            steps {
                sh 'python3 infra/azure/registry-digests.py'
                script {
                    if (readFile('build.txt').trim() || readFile('promote.txt').trim()) {
                        withCredentials([usernamePassword(credentialsId: 'dockerhub-aymen',
                            usernameVariable: 'REGISTRY_USER', passwordVariable: 'REGISTRY_TOKEN')]) {
                            sh 'bash infra/azure/push.sh'
                        }
                    } else {
                        echo 'Both images available. No build or push.'
                    }
                    def tags = readFile('images.env').trim().split('\\n')
                    env.BACKEND_TAG = tags[0].split('=')[1]
                    env.FRONTEND_TAG = tags[1].split('=')[1]
                }
                archiveArtifacts artifacts: 'images.env,azure-*-image.json,docker-compose.delivery.yml,.env.delivery.example', fingerprint: true
            }
        }

        stage('Azure VM and K3s') {
            when { expression { !(env.ACTION in ['NONE', 'SKIP']) } }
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
                        tr -d '\\r' < "$AZURE_SETTINGS" > "$settings_file"
                        . "$settings_file"
                        rm -f "$settings_file"
                        trap - EXIT
                        set +a
                        case "$ACTION" in
                            STATUS|PAUSE) python3 infra/azure/vm.py "$ACTION" ;;
                            START) python3 infra/azure/vm.py START --health ;;
                            PLAN_DESTROY) bash infra/azure/provision.sh PLAN_DESTROY ;;
                            DEPLOY)
                                bash infra/azure/provision.sh
                                python3 infra/azure/vm.py START
                                bash infra/azure/deploy.sh
                                terraform -chdir=infra/terraform/azure output -raw app_url > azure-url.txt
                                ;;
                            *) exit 2 ;;
                        esac
                    '''
                }
            }
        }

        stage('Verify Azure HTTPS reservation') {
            when { expression { env.ACTION == 'DEPLOY' } }
            steps {
                withCredentials([string(credentialsId: 'smartcampus-azure-demo-password',
                    variable: 'SMARTCAMPUS_SMOKE_PASSWORD')]) {
                    sh '''
                        set +x
                        set -eu
                        export SMARTCAMPUS_ORIGIN="$(cat azure-url.txt)"
                        python3 infra/minikube/smoke.py "$SMARTCAMPUS_ORIGIN" "$BACKEND_TAG" > azure-verification.json
                        cat azure-verification.json
                    '''
                }
                archiveArtifacts artifacts: 'azure-url.txt,azure-verification.json'
            }
        }
    }
}
