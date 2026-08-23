package dev.webuijvm.chat;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ChatRepository extends JpaRepository<Chat, UUID> {

	List<Chat> findByOwnerIdOrderByCreatedAtDesc(UUID ownerId);

	Optional<Chat> findByIdAndOwnerId(UUID id, UUID ownerId);
}
