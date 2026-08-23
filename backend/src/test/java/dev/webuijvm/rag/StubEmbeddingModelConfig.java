package dev.webuijvm.rag;

import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

@TestConfiguration(proxyBeanMethods = false)
public class StubEmbeddingModelConfig {

	/** Same reasoning as StubChatModelConfig: @Primary wins the ambiguity
	 * between this and the real Ollama-backed EmbeddingModel still on the
	 * classpath, so pgvector's autoconfiguration resolves to this one. */
	@Bean
	@Primary
	EmbeddingModel stubEmbeddingModel() {
		return new StubEmbeddingModel();
	}
}
