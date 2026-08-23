package dev.webuijvm.chat;

import java.security.Principal;
import java.util.List;
import java.util.UUID;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Controller;

@Controller
class ChatStreamController {

	private static final int RAG_TOP_K = 3;

	private final ChatClient chatClient;
	private final ChatRepository chatRepository;
	private final ChatMessageRepository messageRepository;
	private final SimpMessagingTemplate messagingTemplate;
	private final VectorStore vectorStore;

	ChatStreamController(
			ChatClient.Builder chatClientBuilder,
			ChatRepository chatRepository,
			ChatMessageRepository messageRepository,
			SimpMessagingTemplate messagingTemplate,
			VectorStore vectorStore) {
		this.chatClient = chatClientBuilder.build();
		this.chatRepository = chatRepository;
		this.messageRepository = messageRepository;
		this.messagingTemplate = messagingTemplate;
		this.vectorStore = vectorStore;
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

		// Scoped to this user's own uploads via the same ownerId metadata
		// KnowledgeController writes at ingest time — retrieval never crosses
		// between users' knowledge bases. Nothing uploaded yet just means an
		// empty list here, which quietly falls back to a plain, uncontextualized
		// chat rather than needing a separate code path.
		List<Document> relevant = vectorStore.similaritySearch(SearchRequest.builder()
				.query(request.content())
				.topK(RAG_TOP_K)
				.filterExpression("ownerId == '" + userId + "'")
				.build());

		ChatClient.ChatClientRequestSpec prompt = chatClient.prompt().user(request.content());
		if (!relevant.isEmpty()) {
			String context = relevant.stream().map(Document::getText).reduce("", (a, b) -> a + "\n\n---\n\n" + b);
			prompt = prompt.system(
					"Answer using the following context if it's relevant to the question. "
							+ "If the context doesn't help, just answer normally.\n\n" + context);
		}

		String destination = "/queue/chats." + chatId;
		StringBuilder assistantReply = new StringBuilder();

		prompt.stream().content().toStream().forEach(token -> {
			assistantReply.append(token);
			messagingTemplate.convertAndSendToUser(principal.getName(), destination, ChatToken.chunk(token));
		});

		messageRepository.save(new ChatMessage(chat, MessageRole.ASSISTANT, assistantReply.toString()));

		List<String> citations =
				relevant.stream().map(doc -> (String) doc.getMetadata().get("filename")).distinct().toList();
		messagingTemplate.convertAndSendToUser(principal.getName(), destination, ChatToken.done(citations));
	}

	private static UUID currentUserId(Principal principal) {
		if (principal instanceof JwtAuthenticationToken jwtAuth) {
			return UUID.fromString(jwtAuth.getToken().getClaimAsString("userId"));
		}
		throw new IllegalStateException("Unexpected STOMP principal type: " + principal);
	}
}
