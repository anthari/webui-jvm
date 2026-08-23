package dev.webuijvm.core.auth;

import dev.webuijvm.core.user.User;
import dev.webuijvm.core.user.UserRepository;
import java.util.List;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
class AppUserDetailsService implements UserDetailsService {

	private final UserRepository userRepository;

	AppUserDetailsService(UserRepository userRepository) {
		this.userRepository = userRepository;
	}

	@Override
	public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
		User user = userRepository
				.findByEmail(email)
				.orElseThrow(() -> new UsernameNotFoundException("No user with email " + email));

		String password = user.getPasswordHash();
		if (password == null) {
			// account only has an OAuth2 (GitHub) identity — no local password to authenticate with
			throw new UsernameNotFoundException("Account " + email + " has no local password; sign in with GitHub");
		}

		return org.springframework.security.core.userdetails.User.builder()
				.username(user.getEmail())
				.password(password)
				.authorities(List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole())))
				.build();
	}
}
