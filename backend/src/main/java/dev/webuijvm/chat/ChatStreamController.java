package dev.webuijvm.chat;

import java.security.Principal;
import java.util.UUID;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Controller;

@Controller
class ChatStreamController {

	private final ChatClient chatClient;
	private final ChatRepository chatRepository;
	private final ChatMessageRepository messageRepository;
	private final SimpMessagingTemplate messagingTemplate;

	ChatStreamController(
			ChatClient.Builder chatClientBuilder,
			ChatRepository chatRepository,
			ChatMessageRepository messageRepository,
			SimpMessagingTemplate messagingTemplate) {
		this.chatClient = chatClientBuilder.build();
		this.chatRepository = chatRepository;
		this.messageRepository = messageRepository;
		this.messagingTemplate = messagingTemplate;
	}

	/**
	 * Blocks the calling thread for as long as the model takes to finish
	 * streaming — fine here because {@link WebSocketConfig} put this channel on
	 * virtual threads. The imperative {@code .toStream().forEach(...)} reads
	 * like synchronous code; there's no WebFlux/Reactor scheduling to reason
	 * about even though the underlying Spring AI call is reactive under the hood.
	 */
	@MessageMapping("/chats/{chatId}/send")
	void send(@DestinationVariable UUID chatId, SendMessageRequest request, Principal principal) {
		UUID userId = currentUserId(principal);
		Chat chat = chatRepository
				.findByIdAndOwnerId(chatId, userId)
				.orElseThrow(() -> new IllegalArgumentException("No such chat: " + chatId));

		messageRepository.save(new ChatMessage(chat, MessageRole.USER, request.content()));

		String destination = "/queue/chats." + chatId;
		StringBuilder assistantReply = new StringBuilder();

		chatClient
				.prompt()
				.user(request.content())
				.stream()
				.content()
				.toStream()
				.forEach(token -> {
					assistantReply.append(token);
					messagingTemplate.convertAndSendToUser(principal.getName(), destination, new ChatToken(token, false));
				});

		messageRepository.save(new ChatMessage(chat, MessageRole.ASSISTANT, assistantReply.toString()));
		messagingTemplate.convertAndSendToUser(principal.getName(), destination, new ChatToken("", true));
	}

	private static UUID currentUserId(Principal principal) {
		if (principal instanceof JwtAuthenticationToken jwtAuth) {
			return UUID.fromString(jwtAuth.getToken().getClaimAsString("userId"));
		}
		throw new IllegalStateException("Unexpected STOMP principal type: " + principal);
	}
}
