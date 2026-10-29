pipeline {
    agent any
    tools { nodejs 'NodeJS 22.16.0' }
    options {
        skipDefaultCheckout(true)
        disableConcurrentBuilds()
    }
    parameters {
        booleanParam(name: 'PUBLISH_IMAGES', defaultValue: true,
                     description: 'Publier les images privees GHCR apres succes (main uniquement).')
    }
    environment {
        BACKEND_IMAGE = 'ghcr.io/0xshazam/smartcompus-backend'
        FRONTEND_IMAGE = 'ghcr.io/0xshazam/smartcompus-frontend'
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
                    sh 'VITE_API_URL= npm run build'
                }
            }
        }
        stage('Archive artifacts') {
            steps {
                archiveArtifacts artifacts: 'backend/target/*.jar,frontend/dist/**', fingerprint: true
            }
        }
        stage('Build images') {
            steps {
                sh '''docker version
                    docker buildx version
                    docker buildx build --load --label "org.opencontainers.image.revision=$GIT_COMMIT" --tag "$BACKEND_IMAGE:$IMAGE_TAG" backend
                    docker buildx build --load --label "org.opencontainers.image.revision=$GIT_COMMIT" --tag "$FRONTEND_IMAGE:$IMAGE_TAG" frontend'''
            }
        }
        stage('Publish images') {
            when { expression { params.PUBLISH_IMAGES && env.GIT_BRANCH in ['origin/main', 'main'] } }
            steps {
                withCredentials([usernamePassword(credentialsId: 'ghcr-smartcompus',
                                 usernameVariable: 'REGISTRY_USER', passwordVariable: 'REGISTRY_TOKEN')]) {
                    sh '''set +x
                        DOCKER_CONFIG=$(mktemp -d)
                        export DOCKER_CONFIG
                        trap 'rm -rf "$DOCKER_CONFIG"' EXIT
                        printf '%s' "$REGISTRY_TOKEN" | docker login ghcr.io --username "$REGISTRY_USER" --password-stdin
                        docker push "$BACKEND_IMAGE:$IMAGE_TAG"
                        docker push "$FRONTEND_IMAGE:$IMAGE_TAG"
                        docker tag "$BACKEND_IMAGE:$IMAGE_TAG" "$BACKEND_IMAGE:main"
                        docker tag "$FRONTEND_IMAGE:$IMAGE_TAG" "$FRONTEND_IMAGE:main"
                        docker push "$BACKEND_IMAGE:main"
                        docker push "$FRONTEND_IMAGE:main"'''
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
