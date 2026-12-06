
package com.example.standupbot.service;

import com.example.standupbot.dto.GitHubRepositoryConnectRequest;
import com.example.standupbot.dto.GitHubRepositoryResponse;
import com.example.standupbot.entity.GitHubRepository;
import com.example.standupbot.entity.Team;
import com.example.standupbot.exception.ConflictException;
import com.example.standupbot.exception.GitHubIntegrationException;
import com.example.standupbot.exception.ResourceNotFoundException;
import com.example.standupbot.repository.GitHubRepositoryRepository;
import com.example.standupbot.repository.TeamRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientResponseException;

import java.util.List;

@Service
public class GitHubRepositoryService {

    private final GitHubRepositoryRepository repository;
    private final TeamRepository teamRepository;
    private final GitHubAppService gitHubAppService;
    private final GitHubClient gitHubClient;

    public GitHubRepositoryService(
            GitHubRepositoryRepository repository,
            TeamRepository teamRepository,
            GitHubAppService gitHubAppService,
            GitHubClient gitHubClient
    ) {
        this.repository = repository;
        this.teamRepository = teamRepository;
        this.gitHubAppService = gitHubAppService;
        this.gitHubClient = gitHubClient;
    }

    @Transactional
    public GitHubRepositoryResponse connectRepository(
            Long teamId,
            GitHubRepositoryConnectRequest request
    ) {
        Team team = teamRepository.findById(teamId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Team not found with ID: " + teamId
                        )
                );

        if (repository.existsByTeamIdAndGithubRepoId(
                teamId, request.githubRepoId())) {
            throw new ConflictException(
                    "This GitHub repository is already connected to the team"
            );
        }

        try {
            String token = gitHubAppService.generateInstallationToken(
                    request.installationId()
            );

            GitHubClient.GitHubRepositoryDetails details =
                    gitHubClient.fetchRepository(
                            request.githubRepoId(),
                            token
                    );

            if (details == null
                    || details.id() == null
                    || details.owner() == null
                    || details.owner().login() == null
                    || details.name() == null
                    || details.fullName() == null) {
                throw new GitHubIntegrationException(
                        "GitHub returned incomplete repository information",
                        null
                );
            }

            GitHubRepository githubRepository = new GitHubRepository();

            githubRepository.setTeam(team);
            githubRepository.setInstallationId(request.installationId());
            githubRepository.setGithubRepoId(details.id());
            githubRepository.setOwner(details.owner().login());
            githubRepository.setName(details.name());
            githubRepository.setFullName(details.fullName());
            githubRepository.setActive(true);

            GitHubRepository saved = repository.save(githubRepository);

            return GitHubRepositoryResponse.from(saved);

        } catch (HttpClientErrorException.NotFound exception) {
            throw new ResourceNotFoundException(
                    "Repository was not found or is not accessible to this GitHub App installation"
            );
        } catch (RestClientResponseException exception) {
            throw new GitHubIntegrationException(
                    "GitHub API request failed with status "
                            + exception.getStatusCode().value(),
                    exception
            );
        } catch (GitHubIntegrationException
                 | ResourceNotFoundException
                 | ConflictException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new GitHubIntegrationException(
                    "Unable to connect GitHub repository",
                    exception
            );
        }
    }

    @Transactional(readOnly = true)
    public List<GitHubRepositoryResponse> getRepositories(Long teamId) {

        if (!teamRepository.existsById(teamId)) {
            throw new ResourceNotFoundException(
                    "Team not found with ID: " + teamId
            );
        }

        return repository.findByTeamIdAndActiveTrue(teamId)
                .stream()
                .map(GitHubRepositoryResponse::from)
                .toList();
    }

    @Transactional
    public void disconnectRepository(Long teamId, Long repoId) {

        GitHubRepository githubRepository =
                repository.findByIdAndTeamId(repoId, teamId)
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "GitHub repository not found for this team"
                                )
                        );

        // Soft disconnect: preserve the repository record and its history.
        githubRepository.setActive(false);

        repository.save(githubRepository);
    }
}
