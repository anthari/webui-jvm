package dev.webuijvm.tools.github;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.service.annotation.GetExchange;

/**
 * Declarative HTTP interface (Spring 6+) — Spring generates the implementation
 * at runtime via {@link org.springframework.web.service.invoker.HttpServiceProxyFactory}.
 * No hand-written client code, no manual JSON wiring.
 */
public interface GitHubClient {

	@GetExchange("/repos/{owner}/{repo}")
	GitHubRepo getRepository(@PathVariable String owner, @PathVariable String repo);
}
