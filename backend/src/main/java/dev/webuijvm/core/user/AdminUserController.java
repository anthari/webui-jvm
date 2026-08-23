package dev.webuijvm.core.user;

import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class AdminUserController {

	private final UserRepository userRepository;

	AdminUserController(UserRepository userRepository) {
		this.userRepository = userRepository;
	}

	/**
	 * Enforced by method security ({@code @EnableMethodSecurity} in SecurityConfig),
	 * not by a URL pattern rule — the check travels with the method even if this
	 * endpoint gets called from somewhere else internally later.
	 */
	@PreAuthorize("hasRole('ADMIN')")
	@GetMapping("/api/admin/users")
	List<UserSummary> listUsers() {
		return userRepository.findAll().stream().map(UserSummary::of).toList();
	}
}
