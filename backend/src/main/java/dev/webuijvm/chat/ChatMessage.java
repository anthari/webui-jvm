package dev.webuijvm.chat;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

@Entity
@Table(name = "chat_message")
public class ChatMessage {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	private UUID id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "chat_id", nullable = false)
	private Chat chat;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private MessageRole role;

	// @Lob would map this to a Postgres large object (oid), not a text column —
	// large objects need an explicit transaction to read (autocommit fails with
	// "Large Objects may not be used in auto-commit mode"). columnDefinition
	// sidesteps that entirely and gets the unbounded text column we actually want.
	@Column(nullable = false, columnDefinition = "text")
	private String content;

	@Column(nullable = false, updatable = false)
	private Instant createdAt;

	protected ChatMessage() {
		// required by JPA
	}

	public ChatMessage(Chat chat, MessageRole role, String content) {
		this.chat = chat;
		this.role = role;
		this.content = content;
		this.createdAt = Instant.now();
	}

	public @Nullable UUID getId() {
		return id;
	}

	public Chat getChat() {
		return chat;
	}

	public MessageRole getRole() {
		return role;
	}

	public String getContent() {
		return content;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}
}
