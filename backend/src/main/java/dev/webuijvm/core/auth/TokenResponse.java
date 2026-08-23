package dev.webuijvm.core.auth;

record TokenResponse(String accessToken, String tokenType, long expiresInSeconds) {

	static TokenResponse bearer(String token, long expiresInSeconds) {
		return new TokenResponse(token, "Bearer", expiresInSeconds);
	}
}
