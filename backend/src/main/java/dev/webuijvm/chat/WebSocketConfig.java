package dev.webuijvm.chat;

import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

@Configuration
@EnableWebSocketMessageBroker
class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

	private final JwtStompAuthInterceptor jwtStompAuthInterceptor;

	WebSocketConfig(JwtStompAuthInterceptor jwtStompAuthInterceptor) {
		this.jwtStompAuthInterceptor = jwtStompAuthInterceptor;
	}

	@Override
	public void registerStompEndpoints(StompEndpointRegistry registry) {
		registry.addEndpoint("/ws");
	}

	@Override
	public void configureMessageBroker(MessageBrokerRegistry registry) {
		registry.enableSimpleBroker("/queue", "/topic");
		registry.setApplicationDestinationPrefixes("/app");
		registry.setUserDestinationPrefix("/user");
	}

	@Override
	public void configureClientInboundChannel(ChannelRegistration registration) {
		registration.interceptors(jwtStompAuthInterceptor);
		// A streamed chat response holds this thread for as long as the model
		// takes to finish — the default fixed-size pool here would cap how many
		// chats can stream concurrently. Virtual threads make that a non-issue,
		// same reasoning as spring.threads.virtual.enabled for the HTTP side,
		// just a separate executor Spring Messaging owns on its own — Spring
		// MVC's virtual-thread switch doesn't reach this one automatically.
		registration.taskExecutor(virtualThreadExecutor("stomp-in-"));
	}

	@Override
	public void configureClientOutboundChannel(ChannelRegistration registration) {
		registration.taskExecutor(virtualThreadExecutor("stomp-out-"));
	}

	private static ThreadPoolTaskExecutor virtualThreadExecutor(String threadNamePrefix) {
		ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
		executor.setVirtualThreads(true);
		executor.setThreadNamePrefix(threadNamePrefix);
		return executor;
	}
}
