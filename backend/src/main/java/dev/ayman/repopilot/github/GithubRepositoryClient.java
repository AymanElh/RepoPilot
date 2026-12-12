package dev.ayman.repopilot.github;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.net.URI;
import java.net.http.HttpClient;
import java.time.Duration;

@Component
public class GithubRepositoryClient {

    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(10);
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(30);

    private final RestClient restClient;

    public GithubRepositoryClient() {
        this("");
    }

    @Autowired
    public GithubRepositoryClient(@Value("${repopilot.github.token:}") String token) {
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(CONNECT_TIMEOUT)
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(READ_TIMEOUT);

        RestClient.Builder builder = RestClient.builder()
                .baseUrl("https://api.github.com")
                .requestFactory(requestFactory)
                .defaultHeader("Accept", "application/vnd.github+json")
                .defaultHeader("User-Agent", "RepoPilot")
                .defaultHeader("X-GitHub-Api-Version", "2022-11-28");

        if (token != null && !token.isBlank()) {
            builder.defaultHeader("Authorization", "Bearer " + token);
        }
        this.restClient = builder.build();
    }

    public GithubRepositoryInfo fetchRepo(String url) {
        URI uri = URI.create(url);

        String[] parts = uri.getPath().substring(1).split("/");

        String owner = parts[0];
        String repo = parts[1];

        GithubRepoResponse repository = restClient.get()
                .uri("/repos/{owner}/{repo}", owner, repo)
                .retrieve()
                .body(GithubRepoResponse.class);

        if (repository == null || repository.default_branch() == null || repository.default_branch().isBlank()) {
            throw new IllegalArgumentException("Repository not found");
        }

        GithubCommitResponse commit = restClient.get()
                .uri("/repos/{owner}/{repo}/commits/{branch}", owner, repo, repository.default_branch())
                .retrieve()
                .body(GithubCommitResponse.class);

        if (commit == null || commit.sha() == null || commit.sha().isBlank()) {
            throw new IllegalArgumentException("Empty commit response");
        }

        return new GithubRepositoryInfo(owner, repo, repository.default_branch(), commit.sha());
    }

    private record GithubRepoResponse(String default_branch) {
    }

    private record GithubCommitResponse(String sha) {
    }
}
