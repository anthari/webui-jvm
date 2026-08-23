package dev.webuijvm.core.auth;

import dev.webuijvm.core.user.Role;
import dev.webuijvm.core.user.User;
import dev.webuijvm.core.user.UserRepository;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
class AuthController {

	private final UserRepository userRepository;
	private final PasswordEncoder passwordEncoder;
	private final AuthenticationManager authenticationManager;
	private final TokenService tokenService;

	AuthController(
			UserRepository userRepository,
			PasswordEncoder passwordEncoder,
			AuthenticationManager authenticationManager,
			TokenService tokenService) {
		this.userRepository = userRepository;
		this.passwordEncoder = passwordEncoder;
		this.authenticationManager = authenticationManager;
		this.tokenService = tokenService;
	}

	@PostMapping("/api/auth/register")
	ResponseEntity<TokenResponse> register(@Valid @RequestBody RegisterRequest request) {
		if (userRepository.findByEmail(request.email()).isPresent()) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "An account already exists for this email");
		}

		User user = new User(
				request.email(), request.displayName(), passwordEncoder.encode(request.password()), Role.USER);
		userRepository.save(user);

		return ResponseEntity.status(HttpStatus.CREATED).body(TokenResponse.bearer(tokenService.issueFor(user), 3600));
	}

	@PostMapping("/api/auth/login")
	TokenResponse login(@Valid @RequestBody LoginRequest request) {
		authenticationManager.authenticate(
				new UsernamePasswordAuthenticationToken(request.email(), request.password()));

		User user = userRepository
				.findByEmail(request.email())
				.orElseThrow(() -> new IllegalStateException("Authenticated user vanished mid-request"));

		return TokenResponse.bearer(tokenService.issueFor(user), 3600);
	}
}
