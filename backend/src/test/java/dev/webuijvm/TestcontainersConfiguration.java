package dev.webuijvm;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

	@Bean
	@ServiceConnection
	PostgreSQLContainer postgresContainer() {
		// pgvector/pgvector, not postgres — RAG's embedding column needs the
		// extension, which vanilla Postgres images don't ship.
		// asCompatibleSubstituteFor tells Testcontainers this non-canonically-named
		// image still speaks the Postgres protocol its wait strategy expects.
		DockerImageName pgvectorImage =
				DockerImageName.parse("pgvector/pgvector:pg17").asCompatibleSubstituteFor("postgres");
		return new PostgreSQLContainer(pgvectorImage);
	}

}
