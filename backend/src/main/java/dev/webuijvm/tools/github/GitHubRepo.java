package dev.webuijvm.tools.github;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import org.jspecify.annotations.Nullable;

@JsonIgnoreProperties(ignoreUnknown = true)
public record GitHubRepo(
		long id,
		String name,
		@JsonProperty("full_name") String fullName,
		@Nullable String description,
		@JsonProperty("stargazers_count") int stargazersCount) {
}
