
package com.example.standupbot.exception;

public class GitHubIntegrationException extends StandupBotException {

    public GitHubIntegrationException(String message, Throwable cause) {
        super("GITHUB_INTEGRATION_ERROR", message, cause);
    }
}
