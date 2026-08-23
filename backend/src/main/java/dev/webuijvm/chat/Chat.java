package dev.webuijvm.chat;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * Deliberately holds only the owner's {@code UUID}, not a JPA relationship to
 * {@code core.user.User} — that type lives in a nested package of another
 * Modulith module ({@code core}), and reaching into it directly would be a
 * boundary violation (ModularityTests would fail the build). Modules here
 * talk to each other by id, not by sharing entity object graphs; the id
 * itself comes from the "userId" claim already sitting in every validated JWT.
 */
@Entity
@Table(name = "chat")
public class Chat {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	private UUID id;

	@Column(nullable = false)
	private UUID ownerId;

	@Column(nullable = false)
	private String title;

	@Column(nullable = false, updatable = false)
	private Instant createdAt;

	protected Chat() {
		// required by JPA
	}

	public Chat(UUID ownerId, String title) {
		this.ownerId = ownerId;
		this.title = title;
		this.createdAt = Instant.now();
	}

	public @Nullable UUID getId() {
		return id;
	}

	public UUID getOwnerId() {
		return ownerId;
	}

	public String getTitle() {
		return title;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}
}
