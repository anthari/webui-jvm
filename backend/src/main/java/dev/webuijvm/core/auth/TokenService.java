package dev.webuijvm.core.auth;

import dev.webuijvm.core.user.User;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

@Service
class TokenService {

	private static final String ISSUER = "webui-jvm";

	private final JwtEncoder jwtEncoder;

	TokenService(JwtEncoder jwtEncoder) {
		this.jwtEncoder = jwtEncoder;
	}

	String issueFor(User user) {
		Instant now = Instant.now();
		JwtClaimsSet claims = JwtClaimsSet.builder()
				.issuer(ISSUER)
				.subject(user.getEmail())
				.issuedAt(now)
				.expiresAt(now.plus(1, ChronoUnit.HOURS))
				.claim("userId", user.getId().toString())
				.claim("role", user.getRole().name())
				.claim("displayName", user.getDisplayName())
				.build();

		return jwtEncoder
				.encode(JwtEncoderParameters.from(JwsHeader.with(SignatureAlgorithm.RS256).build(), claims))
				.getTokenValue();
	}
}
