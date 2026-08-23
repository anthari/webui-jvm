package dev.webuijvm.core.user;

import java.util.UUID;

public record UserSummary(UUID id, String email, String displayName, Role role) {

	static UserSummary of(User user) {
		return new UserSummary(user.getId(), user.getEmail(), user.getDisplayName(), user.getRole());
	}
}
