
#!/usr/bin/env groovy

/**
 * Update Kubernetes manifests with new image tags
 */
def call(Map config = [:]) {

    def imageTag = config.imageTag ?: error("Image tag is required")
    def manifestsPath = config.manifestsPath ?: 'kubernetes'
    def gitCredentials = config.gitCredentials ?: 'github-credentials'
    def gitUserName = config.gitUserName ?: 'Jenkins CI'
    def gitUserEmail = config.gitUserEmail ?: 'jenkins@example.com'

    def dockerUsername = config.dockerUsername ?: '2702005'
    def gitRepo = config.gitRepo ?: 'https://github.com/PranayThombre/E-Commerce_Application.git'
    def gitBranch = config.gitBranch ?: 'main'

    echo "Updating Kubernetes manifests with image tag: ${imageTag}"

    withCredentials([usernamePassword(
        credentialsId: gitCredentials,
        usernameVariable: 'GIT_USERNAME',
        passwordVariable: 'GIT_PASSWORD'
    )]) {

        sh """
            git config user.name "${gitUserName}"
            git config user.email "${gitUserEmail}"

            # Update main application image
            sed -i "s|image: .*easyshop-app:.*|image: ${dockerUsername}/easyshop-app:${imageTag}|g" \
                ${manifestsPath}/08-easyshop-deployment.yaml

            # Update migration image if file exists
            if [ -f "${manifestsPath}/12-migration-job.yaml" ]; then
                sed -i "s|image: .*easyshop-migration:.*|image: ${dockerUsername}/easyshop-migration:${imageTag}|g" \
                    ${manifestsPath}/12-migration-job.yaml
            fi

            # Update ingress domain if file exists
            if [ -f "${manifestsPath}/10-ingress.yaml" ]; then
                sed -i "s|host: .*|host: easyshop.letsdeployit.com|g" \
                    ${manifestsPath}/10-ingress.yaml
            fi

            # Check for changes
            if git diff --quiet; then
                echo "No changes to commit"
            else
                git add ${manifestsPath}/*.yaml

                git commit -m "Update image tags to ${imageTag} [ci skip]"

                git remote set-url origin \
                    "https://\${GIT_USERNAME}:\${GIT_PASSWORD}@github.com/PranayThombre/E-Commerce_Application.git"

                git push origin HEAD:${gitBranch}
            fi
        """
    }
}
