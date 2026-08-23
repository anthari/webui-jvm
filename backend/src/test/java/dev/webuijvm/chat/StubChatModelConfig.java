package dev.webuijvm.chat;

import org.springframework.ai.chat.model.ChatModel;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

@TestConfiguration(proxyBeanMethods = false)
public class StubChatModelConfig {

	/**
	 * {@code @Primary} so Spring AI's own autoconfiguration — which builds the
	 * default {@code ChatClient.Builder} from whichever single ChatModel
	 * candidate it finds — resolves to this one instead of erroring out over
	 * two ChatModel beans (this one plus the real Ollama-backed one still on
	 * the classpath).
	 */
	@Bean
	@Primary
	ChatModel stubChatModel() {
		return new StubChatModel();
	}
}
