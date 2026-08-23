package dev.webuijvm.chat;

import java.time.Instant;
import java.util.UUID;

record ChatMessageView(UUID id, MessageRole role, String content, Instant createdAt) {

	static ChatMessageView of(ChatMessage message) {
		return new ChatMessageView(message.getId(), message.getRole(), message.getContent(), message.getCreatedAt());
	}
}
