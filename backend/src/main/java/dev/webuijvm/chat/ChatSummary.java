package dev.webuijvm.chat;

import java.time.Instant;
import java.util.UUID;

record ChatSummary(UUID id, String title, Instant createdAt) {

	static ChatSummary of(Chat chat) {
		return new ChatSummary(chat.getId(), chat.getTitle(), chat.getCreatedAt());
	}
}
