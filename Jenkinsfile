pipeline {
    agent any
    tools {
        nodejs 'NodeJS 22.16.0'
    }
    options {
        skipDefaultCheckout(true)
    }
    stages {
        stage('Checkout') {
            steps {
                checkout scm
                sh 'git rev-parse HEAD'
            }
        }
        stage('Test') {
            steps {
                dir('backend') {
                    sh 'sh ./mvnw -B clean test'
                }
            }
        }
        stage('Build') {
            steps {
                dir('backend') {
                    sh 'sh ./mvnw -B package -DskipTests'
                }
                dir('frontend') {
                    sh 'npm ci'
                    sh 'npm run build'
                }
            }
        }
    }
    post {
        always {
            junit testResults: 'backend/target/surefire-reports/*.xml', allowEmptyResults: true
        }
        success {
            archiveArtifacts artifacts: 'backend/target/*.jar,frontend/dist/**', fingerprint: true
        }
    }
}
