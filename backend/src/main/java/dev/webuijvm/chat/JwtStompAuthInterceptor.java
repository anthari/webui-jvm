package dev.webuijvm.chat;

import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.stereotype.Component;

/**
 * The browser can't attach a custom Authorization header to the WebSocket
 * handshake itself, so the HTTP-level SecurityFilterChain permits {@code /ws}
 * outright and authentication happens one layer up instead — on the STOMP
 * CONNECT frame, which does support arbitrary headers. Reuses the same
 * JwtDecoder/JwtAuthenticationConverter beans the REST resource server uses,
 * so a token means the same thing on both transports.
 */
@Component
class JwtStompAuthInterceptor implements ChannelInterceptor {

	private final JwtDecoder jwtDecoder;
	private final JwtAuthenticationConverter jwtAuthenticationConverter;

	JwtStompAuthInterceptor(JwtDecoder jwtDecoder, JwtAuthenticationConverter jwtAuthenticationConverter) {
		this.jwtDecoder = jwtDecoder;
		this.jwtAuthenticationConverter = jwtAuthenticationConverter;
	}

	@Override
	public Message<?> preSend(Message<?> message, MessageChannel channel) {
		StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);

		if (accessor != null && StompCommand.CONNECT.equals(accessor.getCommand())) {
			String authHeader = accessor.getFirstNativeHeader("Authorization");
			if (authHeader == null || !authHeader.startsWith("Bearer ")) {
				throw new AuthenticationCredentialsNotFoundException("Missing bearer token on STOMP CONNECT");
			}

			Jwt jwt = jwtDecoder.decode(authHeader.substring("Bearer ".length()));
			Authentication authentication = jwtAuthenticationConverter.convert(jwt);
			accessor.setUser(authentication);
		}

		return message;
	}
}
