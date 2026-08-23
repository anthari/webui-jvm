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
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.messaging.converter.JacksonJsonMessageConverter;
import org.springframework.messaging.simp.stomp.StompFrameHandler;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;

/**
 * Uploads a document, asks a question, and checks the uploaded file comes
 * back as a citation — proving KnowledgeController's ingestion and
 * ChatStreamController's retrieval actually share the same vector store and
 * the same ownerId scoping, not just that each half compiles in isolation.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
@Import({TestcontainersConfiguration.class, StubChatModelConfig.class, StubEmbeddingModelConfig.class})
class RagChatIT {

	@LocalServerPort
	private int port;

	@Autowired
	private TestRestTemplate restTemplate;

	@Test
	void uploadedDocumentComesBackAsACitationForARelatedQuestion() throws Exception {
		String token = registerAndGetToken();
		uploadDocument(token, "facts.txt", "The secret code word is octopus-fandango.");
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

		session.send("/app/chats/" + chatId + "/send", new SendMessageRequest("What is the secret code word?"));

		ChatToken chunk;
		do {
			chunk = tokenQueue.poll(5, TimeUnit.SECONDS);
			assertThat(chunk).as("timed out waiting for a streamed token").isNotNull();
		} while (!chunk.done());

		assertThat(chunk.citations()).containsExactly("facts.txt");
	}

	private String registerAndGetToken() {
		HttpHeaders headers = new HttpHeaders();
		headers.setContentType(MediaType.APPLICATION_JSON);
		String body =
				"""
				{"email":"rag-tester@example.com","displayName":"RAG Tester","password":"correct-horse"}
				""";

		var response = restTemplate.postForEntity("/api/auth/register", new HttpEntity<>(body, headers), String.class);
		return JsonPath.read(response.getBody(), "$.accessToken");
	}

	private void uploadDocument(String token, String filename, String content) {
		HttpHeaders headers = new HttpHeaders();
		headers.setBearerAuth(token);
		headers.setContentType(MediaType.MULTIPART_FORM_DATA);

		MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
		body.add(
				"file",
				new ByteArrayResource(content.getBytes()) {
					@Override
					public String getFilename() {
						return filename;
					}
				});

		var response = restTemplate.postForEntity("/api/knowledge", new HttpEntity<>(body, headers), Void.class);
		assertThat(response.getStatusCode().value()).isEqualTo(201);
	}

	private String createChat(String token) {
		HttpHeaders headers = new HttpHeaders();
		headers.setContentType(MediaType.APPLICATION_JSON);
		headers.setBearerAuth(token);

		var response = restTemplate.postForEntity(
				"/api/chats", new HttpEntity<>("{\"title\":\"RAG test\"}", headers), String.class);
		return JsonPath.read(response.getBody(), "$.id");
	}
}
