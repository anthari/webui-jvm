package dev.webuijvm.core.auth;

import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.util.UUID;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

/**
 * A fresh RSA keypair is generated on every startup — fine for this sprint
 * (single instance, tokens don't need to survive a restart) but not how a real
 * deployment would do it: production would load a persisted key from a keystore
 * or secret manager so restarts and multi-instance deployments keep validating
 * the same tokens.
 */
@Configuration
class JwtKeysConfig {

	@Bean
	KeyPair jwtSigningKey() {
		try {
			KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
			generator.initialize(2048);
			return generator.generateKeyPair();
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException("RSA algorithm not available", e);
		}
	}

	@Bean
	JwtEncoder jwtEncoder(KeyPair jwtSigningKey) {
		RSAKey rsaKey = new RSAKey.Builder((RSAPublicKey) jwtSigningKey.getPublic())
				.privateKey((RSAPrivateKey) jwtSigningKey.getPrivate())
				.keyID(UUID.randomUUID().toString())
				.build();
		JWKSet jwkSet = new JWKSet(rsaKey);
		return new NimbusJwtEncoder(new ImmutableJWKSet<>(jwkSet));
	}

	@Bean
	JwtDecoder jwtDecoder(KeyPair jwtSigningKey) {
		return NimbusJwtDecoder.withPublicKey((RSAPublicKey) jwtSigningKey.getPublic()).build();
	}
}
