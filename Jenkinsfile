pipeline {
    agent any
    tools { nodejs 'NodeJS 22.16.0' }
    options {
        skipDefaultCheckout(true)
        disableConcurrentBuilds()
    }
    // GitHub push webhook; the job follows main.
    triggers { githubPush() }
    parameters {
        booleanParam(name: 'PUBLISH_IMAGES', defaultValue: true,
                     description: 'Publier les images sur Docker Hub apres succes (main uniquement).')
    }
    environment {
        // Deux images dans un même dépôt Docker Hub, distinguées par leurs tags.
        IMAGE_REPO = 'docker.io/dgexter/smartcampus'
    }
    stages {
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
        stage('Test') {
            steps { dir('backend') { sh 'sh ./mvnw -B clean test' } }
        }
        stage('Build') {
            steps {
                dir('backend') { sh 'sh ./mvnw -B package -DskipTests' }
                dir('frontend') {
                    sh 'npm ci'
                    sh 'npm test'
                    // URL relative : Nginx relaie /api/ vers le backend livré.
                    sh 'VITE_API_URL= npm run build'
                }
            }
        }
        stage('Archive artifacts') {
            steps {
                archiveArtifacts artifacts: 'backend/target/*.jar,frontend/dist/**', fingerprint: true
            }
        }
        // Les Dockerfiles utilisent le JAR et dist/ produits juste au-dessus.
        stage('Build images') {
            steps {
                sh '''docker version
                    docker buildx version
                    docker buildx build --load --label "org.opencontainers.image.revision=$GIT_COMMIT" --tag "$IMAGE_REPO:backend-$IMAGE_TAG" backend
                    docker buildx build --load --label "org.opencontainers.image.revision=$GIT_COMMIT" --tag "$IMAGE_REPO:frontend-$IMAGE_TAG" frontend'''
            }
        }
        stage('Publish images') {
            // Les branches sont vérifiées ; seule main publie les images.
            when { expression { params.PUBLISH_IMAGES && env.GIT_BRANCH in ['origin/main', 'main'] } }
            steps {
                withCredentials([usernamePassword(credentialsId: 'dockerhub-aymen',
                                 usernameVariable: 'REGISTRY_USER', passwordVariable: 'REGISTRY_TOKEN')]) {
                    sh '''set +x
                        DOCKER_CONFIG=$(mktemp -d)
                        export DOCKER_CONFIG
                        trap 'rm -rf "$DOCKER_CONFIG"' EXIT
                        printf '%s' "$REGISTRY_TOKEN" | docker login --username "$REGISTRY_USER" --password-stdin
                        docker push "$IMAGE_REPO:backend-$IMAGE_TAG"
                        docker push "$IMAGE_REPO:frontend-$IMAGE_TAG"
                        docker tag "$IMAGE_REPO:backend-$IMAGE_TAG" "$IMAGE_REPO:backend-main"
                        docker tag "$IMAGE_REPO:frontend-$IMAGE_TAG" "$IMAGE_REPO:frontend-main"
                        docker push "$IMAGE_REPO:backend-main"
                        docker push "$IMAGE_REPO:frontend-main"'''
                }
                writeFile file: 'images.env', text: "IMAGE_TAG=${env.IMAGE_TAG}\n"
                archiveArtifacts artifacts: 'images.env,docker-compose.delivery.yml,.env.delivery.example', fingerprint: true
            }
        }
    }
    post {
        always { junit testResults: 'backend/target/surefire-reports/*.xml', allowEmptyResults: true }
    }
}
