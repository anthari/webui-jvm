package dev.webuijvm.core.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

record RegisterRequest(
		@Email @NotBlank String email,
		@NotBlank String displayName,
		@NotBlank @Size(min = 8, message = "password must be at least 8 characters") String password) {
}
