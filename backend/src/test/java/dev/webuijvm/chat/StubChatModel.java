package dev.webuijvm.chat;

import java.util.List;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import reactor.core.publisher.Flux;

/**
 * A real Ollama call is slow, non-deterministic, and simply not present in CI
 * — this stubs the one method the streaming path actually needs, so
 * ChatStreamIT proves the WebSocket/STOMP/JWT/persistence wiring works
 * without needing a model anywhere nearby.
 */
class StubChatModel implements ChatModel {

	static final List<String> TOKENS = List.of("Hello", ", ", "world", "!");

	@Override
	public ChatResponse call(Prompt prompt) {
		return new ChatResponse(List.of(new Generation(new AssistantMessage(String.join("", TOKENS)))));
	}

	@Override
	public Flux<ChatResponse> stream(Prompt prompt) {
		return Flux.fromIterable(TOKENS)
				.map(token -> new ChatResponse(List.of(new Generation(new AssistantMessage(token)))));
	}
}
