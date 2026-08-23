package dev.webuijvm.chat;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import dev.webuijvm.TestcontainersConfiguration;
import dev.webuijvm.rag.StubEmbeddingModelConfig;
import java.lang.reflect.Type;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.messaging.converter.JacksonJsonMessageConverter;
import org.springframework.messaging.simp.stomp.StompFrameHandler;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;

/**
 * Registers a real user, opens a real WebSocket, authenticates the STOMP
 * CONNECT frame with a real JWT, sends a chat message and collects the
 * streamed tokens — against {@link StubChatModelConfig}'s canned model, so
 * this is deterministic and needs nothing running outside the JVM.
 *
 * <p>Also imports {@link StubEmbeddingModelConfig}: since sprint 04,
 * ChatStreamController runs a similarity search on every send (empty results
 * are fine, but the embedding call itself still has to succeed), so this test
 * needs a working EmbeddingModel bean even though it isn't testing RAG.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
@Import({TestcontainersConfiguration.class, StubChatModelConfig.class, StubEmbeddingModelConfig.class})
class ChatStreamIT {

	@LocalServerPort
	private int port;

	@Autowired
	private TestRestTemplate restTemplate;

	@Test
	void streamsTokensOverWebSocketAndPersistsBothMessages() throws Exception {
		String token = registerAndGetToken();
		String chatId = createChat(token);

		WebSocketStompClient stompClient = new WebSocketStompClient(new StandardWebSocketClient());
		stompClient.setMessageConverter(new JacksonJsonMessageConverter());

		StompHeaders connectHeaders = new StompHeaders();
		connectHeaders.add("Authorization", "Bearer " + token);

		StompSession session = stompClient
				.connectAsync(
						"ws://localhost:" + port + "/ws",
						new WebSocketHttpHeaders(),
						connectHeaders,
						new StompSessionHandlerAdapter() {})
				.get(5, TimeUnit.SECONDS);

		var tokenQueue = new LinkedBlockingQueue<ChatToken>();
		session.subscribe("/user/queue/chats." + chatId, new StompFrameHandler() {
			@Override
			public Type getPayloadType(StompHeaders headers) {
				return ChatToken.class;
			}

			@Override
			public void handleFrame(StompHeaders headers, Object payload) {
				tokenQueue.add((ChatToken) payload);
			}
		});

		session.send("/app/chats/" + chatId + "/send", new SendMessageRequest("hi there"));

		StringBuilder combined = new StringBuilder();
		ChatToken chunk;
		do {
			chunk = tokenQueue.poll(5, TimeUnit.SECONDS);
			assertThat(chunk).as("timed out waiting for a streamed token").isNotNull();
			combined.append(chunk.content());
		} while (!chunk.done());

		assertThat(combined.toString()).isEqualTo(String.join("", StubChatModel.TOKENS));

		HttpHeaders headers = new HttpHeaders();
		headers.setBearerAuth(token);
		var historyResponse = restTemplate.exchange(
				"/api/chats/" + chatId + "/messages", HttpMethod.GET, new HttpEntity<>(headers), String.class);
		assertThat(historyResponse.getStatusCode().value()).isEqualTo(200);
		assertThat(JsonPath.<Object>read(historyResponse.getBody(), "$[0].role")).isEqualTo("USER");
		assertThat(JsonPath.<String>read(historyResponse.getBody(), "$[0].content")).isEqualTo("hi there");
		assertThat(JsonPath.<Object>read(historyResponse.getBody(), "$[1].role")).isEqualTo("ASSISTANT");
		assertThat(JsonPath.<String>read(historyResponse.getBody(), "$[1].content"))
				.isEqualTo(String.join("", StubChatModel.TOKENS));
	}

	private String registerAndGetToken() {
		HttpHeaders headers = new HttpHeaders();
		headers.setContentType(MediaType.APPLICATION_JSON);
		String body =
				"""
				{"email":"streamer@example.com","displayName":"Stream Tester","password":"correct-horse"}
				""";

		var response = restTemplate.postForEntity("/api/auth/register", new HttpEntity<>(body, headers), String.class);
		return JsonPath.read(response.getBody(), "$.accessToken");
	}

	private String createChat(String token) {
		HttpHeaders headers = new HttpHeaders();
		headers.setContentType(MediaType.APPLICATION_JSON);
		headers.setBearerAuth(token);

		var response = restTemplate.postForEntity(
				"/api/chats", new HttpEntity<>("{\"title\":\"Streaming test\"}", headers), String.class);
		return JsonPath.read(response.getBody(), "$.id");
	}
}
