
/**
 * Update Kubernetes manifests with new image tags
 */
def call(Map config = [:]) {

    // Configuration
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

        // Pass non-secret configuration values to the shell
        withEnv([
            "GIT_REPO=${gitRepo}",
            "GIT_BRANCH=${gitBranch}",
            "GIT_USER_NAME=${gitUserName}",
            "GIT_USER_EMAIL=${gitUserEmail}",
            "DOCKER_USERNAME=${dockerUsername}",
            "IMAGE_TAG=${imageTag}",
            "MANIFESTS_PATH=${manifestsPath}"
        ]) {

            sh '''
                set -eu

                # Configure Git identity
                git config user.name "$GIT_USER_NAME"
                git config user.email "$GIT_USER_EMAIL"

                # Update main application image
                sed -i "s|image: .*easyshop-app:.*|image: ${DOCKER_USERNAME}/easyshop-app:${IMAGE_TAG}|g" \
                    "$MANIFESTS_PATH/08-easyshop-deployment.yaml"

                # Update migration image if file exists
                if [ -f "$MANIFESTS_PATH/12-migration-job.yaml" ]; then
                    sed -i "s|image: .*easyshop-migration:.*|image: ${DOCKER_USERNAME}/easyshop-migration:${IMAGE_TAG}|g" \
                        "$MANIFESTS_PATH/12-migration-job.yaml"
                fi

                # Update ingress domain if file exists
                if [ -f "$MANIFESTS_PATH/10-ingress.yaml" ]; then
                    sed -i "s|host: .*|host: easyshop.letsdeployit.com|g" \
                        "$MANIFESTS_PATH/10-ingress.yaml"
                fi

                # Check for changes
                if git diff --quiet; then
                    echo "No changes to commit"
                else
                    git add "$MANIFESTS_PATH"/*.yaml

                    git commit -m "Update image tags to ${IMAGE_TAG} [ci skip]"

                    # Set clean GitHub remote URL
                    git remote set-url origin "$GIT_REPO"

                    # Create temporary Git authentication helper
                    GIT_ASKPASS=$(mktemp)
                    trap 'rm -f "$GIT_ASKPASS"' EXIT

                    cat > "$GIT_ASKPASS" <<'EOF'
#!/bin/sh
case "$1" in
    *Username*) printf '%s\n' "$GIT_USERNAME" ;;
    *Password*) printf '%s\n' "$GIT_PASSWORD" ;;
esac
EOF

                    chmod 700 "$GIT_ASKPASS"

                    export GIT_ASKPASS
                    export GIT_TERMINAL_PROMPT=0

                    # Push changes to GitHub
                    git push origin "HEAD:$GIT_BRANCH"
                fi
            '''
        }
    }
}
