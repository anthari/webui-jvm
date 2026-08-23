package dev.webuijvm.core.auth;

import dev.webuijvm.core.user.Role;
import dev.webuijvm.core.user.User;
import dev.webuijvm.core.user.UserRepository;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

/**
 * GitHub is only ever used to *prove who you are*; once that's established this
 * mints the same kind of JWT the password-login endpoint issues, so every
 * protected endpoint only ever has to understand one token format regardless
 * of how the caller originally authenticated.
 *
 * <p>Real UI would redirect back to the frontend with the token (e.g. as a
 * fragment) instead of returning JSON directly — there's no frontend yet, so
 * this just hands the token back.
 */
@Component
class GitHubOAuth2LoginSuccessHandler implements AuthenticationSuccessHandler {

	private final UserRepository userRepository;
	private final TokenService tokenService;
	private final ObjectMapper objectMapper;

	GitHubOAuth2LoginSuccessHandler(UserRepository userRepository, TokenService tokenService, ObjectMapper objectMapper) {
		this.userRepository = userRepository;
		this.tokenService = tokenService;
		this.objectMapper = objectMapper;
	}

	@Override
	public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response, Authentication authentication)
			throws IOException, ServletException {
		OAuth2User oAuth2User = (OAuth2User) authentication.getPrincipal();

		String login = String.valueOf(oAuth2User.getAttributes().get("login"));
		Object id = oAuth2User.getAttributes().get("id");
		String githubEmail = (String) oAuth2User.getAttributes().get("email");
		String displayName = (String) oAuth2User.getAttributes().getOrDefault("name", login);

		// GitHub only returns a public email if the user opted in; fall back to a
		// stable synthetic address (same convention GitHub itself uses) so every
		// account still gets a unique key.
		String email = githubEmail != null ? githubEmail : id + "+" + login + "@users.noreply.github.com";

		User user = userRepository
				.findByEmail(email)
				.orElseGet(() -> userRepository.save(new User(email, displayName, null, Role.USER)));

		String token = tokenService.issueFor(user);

		response.setContentType("application/json");
		response.getWriter().write(objectMapper.writeValueAsString(TokenResponse.bearer(token, 3600)));
	}
}
