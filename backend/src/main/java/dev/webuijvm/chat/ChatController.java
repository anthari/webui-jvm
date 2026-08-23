package dev.webuijvm.chat;

import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
class ChatController {

	private final ChatRepository chatRepository;
	private final ChatMessageRepository messageRepository;

	ChatController(ChatRepository chatRepository, ChatMessageRepository messageRepository) {
		this.chatRepository = chatRepository;
		this.messageRepository = messageRepository;
	}

	@PostMapping("/api/chats")
	ResponseEntity<ChatSummary> createChat(
			JwtAuthenticationToken auth, @RequestBody(required = false) CreateChatRequest request) {
		Chat chat = chatRepository.save(new Chat(
				currentUserId(auth), request == null ? CreateChatRequest.DEFAULT_TITLE : request.titleOrDefault()));
		return ResponseEntity.status(HttpStatus.CREATED).body(ChatSummary.of(chat));
	}

	@GetMapping("/api/chats")
	List<ChatSummary> listChats(JwtAuthenticationToken auth) {
		return chatRepository.findByOwnerIdOrderByCreatedAtDesc(currentUserId(auth)).stream()
				.map(ChatSummary::of)
				.toList();
	}

	@GetMapping("/api/chats/{chatId}/messages")
	List<ChatMessageView> listMessages(JwtAuthenticationToken auth, @PathVariable UUID chatId) {
		Chat chat = chatRepository
				.findByIdAndOwnerId(chatId, currentUserId(auth))
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No such chat"));

		return messageRepository.findByChatIdOrderByCreatedAtAsc(chat.getId()).stream()
				.map(ChatMessageView::of)
				.toList();
	}

	static UUID currentUserId(JwtAuthenticationToken auth) {
		Jwt jwt = auth.getToken();
		return UUID.fromString(jwt.getClaimAsString("userId"));
	}
}
