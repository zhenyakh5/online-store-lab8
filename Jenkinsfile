pipeline {
    agent any
    triggers {
        pollSCM('H/2 * * * *')
    }
    options {
        disableConcurrentBuilds()
        skipDefaultCheckout(true)
        timestamps()
        timeout(time: 20, unit: 'MINUTES')
    }
    environment {
        DEPLOY_ENV = "${params.ENVIRONMENT ?: 'dev'}"
        DEPLOY_ROOT = 'C:/ProgramData/Jenkins/deployments/online-store-lab8'
    }

    tools {
        jdk 'jdk21'
        maven 'maven'
    }

    parameters {
        choice(name: 'ENVIRONMENT', choices: ['dev', 'test'], description: 'Выберите окружение')
        booleanParam(name: 'SIMULATE_RUN_FAILURE', defaultValue: false, description: 'Учебная ошибка запуска для проверки rollback')
    }

    stages {
        stage('Checkout') {
            steps {
                checkout scm
            }
        }

        stage('Build') {
            steps {
                bat "mvn clean compile -Dapp.config=config/${params.ENVIRONMENT}.properties"
            }
        }

        stage('Static Analysis') {
            steps {
                bat 'mvn checkstyle:check'
            }
        }

        stage('Test') {
            steps {
                bat "mvn test -Dapp.config=config/${params.ENVIRONMENT}.properties"
            }
        }

        stage('Package') {
            steps {
                bat 'mvn package -DskipTests'
            }
        }

        stage('Check Secret') {
            steps {
                withCredentials([string(credentialsId: 'shop-secret-token', variable: 'APP_SECRET_TOKEN')]) {
                    bat "echo Secret received successfully!"
                }
            }
        }
        stage('Check JAR') {
            steps {
                bat 'jar tf target\\online-store-1.0-SNAPSHOT.jar > target\\jar-contents.txt'
                archiveArtifacts artifacts: 'target/online-store-1.0-SNAPSHOT.jar', fingerprint: true
            }
        }
        stage('Backup') {
            steps {
                bat 'powershell -NoProfile -File scripts/deploy.ps1 -Action Backup -Environment %DEPLOY_ENV% -DeployRoot "%DEPLOY_ROOT%/%DEPLOY_ENV%"'
            }
        }
        stage('Deploy') {
            steps {
                bat 'powershell -NoProfile -File scripts/deploy.ps1 -Action Deploy -Environment %DEPLOY_ENV% -DeployRoot "%DEPLOY_ROOT%/%DEPLOY_ENV%"'
            }
        }
        stage('Run and Verify') {
            steps {
                script {
                    def fault = params.SIMULATE_RUN_FAILURE ? ' -SimulateFailure' : ''
                    bat('powershell -NoProfile -File scripts/deploy.ps1 -Action RunAndVerify -Environment %DEPLOY_ENV% -DeployRoot "%DEPLOY_ROOT%/%DEPLOY_ENV%"' + fault)
                }
            }
        }
    }
    post {
        always {
            junit testResults: 'target/surefire-reports/*.xml', allowEmptyResults: true
        }
    }
}
