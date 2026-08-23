package dev.webuijvm.tools.github;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
class GitHubController {

	private final GitHubClient gitHubClient;

	GitHubController(GitHubClient gitHubClient) {
		this.gitHubClient = gitHubClient;
	}

	@GetMapping("/api/tools/github/{owner}/{repo}")
	GitHubRepo getRepository(@PathVariable String owner, @PathVariable String repo) {
		return gitHubClient.getRepository(owner, repo);
	}
}
