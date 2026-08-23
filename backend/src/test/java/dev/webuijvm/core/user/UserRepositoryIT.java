package dev.webuijvm.core.user;

import static org.assertj.core.api.Assertions.assertThat;

import dev.webuijvm.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

/**
 * Runs against a real Postgres container (see {@link TestcontainersConfiguration}),
 * not an in-memory substitute — an H2 pass here wouldn't catch a Postgres-specific
 * constraint or dialect problem.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(TestcontainersConfiguration.class)
class UserRepositoryIT {

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private TestEntityManager entityManager;

	@Test
	void savesAndFindsUserByEmail() {
		User user = new User("ada@example.com", "Ada Lovelace", "hashed-password", Role.USER);
		entityManager.persistAndFlush(user);

		var found = userRepository.findByEmail("ada@example.com");

		assertThat(found).isPresent();
		assertThat(found.get().getDisplayName()).isEqualTo("Ada Lovelace");
		assertThat(found.get().getId()).isNotNull();
	}

	@Test
	void returnsEmptyForUnknownEmail() {
		var found = userRepository.findByEmail("nobody@example.com");

		assertThat(found).isEmpty();
	}
}
