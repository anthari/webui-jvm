package dev.webuijvm.core.auth;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableMethodSecurity
class SecurityConfig {

	/**
	 * Delegating encoder — bcrypt today, but the encoded value carries an
	 * {id} prefix so a future switch (e.g. to argon2) can read old hashes
	 * while writing new ones with the new algorithm.
	 */
	@Bean
	PasswordEncoder passwordEncoder() {
		return PasswordEncoderFactories.createDelegatingPasswordEncoder();
	}

	@Bean
	AuthenticationManager authenticationManager(UserDetailsService userDetailsService, PasswordEncoder passwordEncoder) {
		DaoAuthenticationProvider provider = new DaoAuthenticationProvider(userDetailsService);
		provider.setPasswordEncoder(passwordEncoder);
		return provider::authenticate;
	}

	/**
	 * The default converter only reads {@code scope}/{@code scp} claims into
	 * {@code SCOPE_*} authorities — it has no idea our tokens carry a custom
	 * "role" claim, so {@code hasRole(...)} would silently evaluate false for
	 * every token without this. Maps "role":"ADMIN" to a ROLE_ADMIN authority.
	 */
	@Bean
	JwtAuthenticationConverter jwtAuthenticationConverter() {
		JwtGrantedAuthoritiesConverter authoritiesConverter = new JwtGrantedAuthoritiesConverter();
		authoritiesConverter.setAuthorityPrefix("ROLE_");
		authoritiesConverter.setAuthoritiesClaimName("role");

		JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
		converter.setJwtGrantedAuthoritiesConverter(authoritiesConverter);
		return converter;
	}

	@Bean
	SecurityFilterChain securityFilterChain(
			HttpSecurity http,
			GitHubOAuth2LoginSuccessHandler oauth2SuccessHandler,
			JwtAuthenticationConverter jwtAuthenticationConverter)
			throws Exception {
		http
				// No HTML form ever submits a state-changing request here — /api/**
				// clients authenticate with a Bearer JWT, not a session cookie, so
				// there's nothing for CSRF protection to guard.
				.csrf(csrf -> csrf.disable())
				// NOT STATELESS: oauth2Login's authorization-code redirect needs
				// somewhere to stash the request state (and PKCE verifier) between
				// the redirect to GitHub and the callback, and the default
				// implementation for that is an HttpSession. IF_REQUIRED only creates
				// one when something actually asks for it — the JWT-authenticated
				// /api/** paths never do, so those calls stay effectively stateless
				// in practice even though the policy technically allows a session.
				.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED))
				.authorizeHttpRequests(authorize -> authorize
						// /ws is intentionally open at the HTTP layer — a browser can't
						// attach a custom Authorization header to a WebSocket handshake,
						// so JwtStompAuthInterceptor authenticates one level up, on the
						// STOMP CONNECT frame itself, which does support custom headers.
						.requestMatchers("/api/auth/**", "/actuator/**", "/oauth2/**", "/login/**", "/ws/**")
						.permitAll()
						.anyRequest()
						.authenticated())
				.oauth2ResourceServer(
						oauth2 -> oauth2.jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter)))
				.oauth2Login(oauth2 -> oauth2.successHandler(oauth2SuccessHandler));

		return http.build();
	}
}
