package dev.webuijvm.rag;

import java.util.ArrayList;
import java.util.List;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.Embedding;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.ai.embedding.EmbeddingResponse;

/**
 * A real embedding call needs Ollama, which isn't in CI. This is a crude
 * bag-of-words hash into a fixed-size vector — not semantically meaningful,
 * but shared words land in the same dimensions, so two chunks that mention
 * the same term score more similar than two that don't. That's enough to
 * prove retrieval actually finds the right chunk without needing a real
 * model anywhere near the test.
 */
class StubEmbeddingModel implements EmbeddingModel {

	static final int DIMENSIONS = 768;

	@Override
	public EmbeddingResponse call(EmbeddingRequest request) {
		List<Embedding> embeddings = new ArrayList<>();
		int index = 0;
		for (String text : request.getInstructions()) {
			embeddings.add(new Embedding(computeVector(text), index++));
		}
		return new EmbeddingResponse(embeddings);
	}

	@Override
	public float[] embed(Document document) {
		return computeVector(document.getText());
	}

	@Override
	public int dimensions() {
		return DIMENSIONS;
	}

	private static float[] computeVector(String text) {
		float[] vector = new float[DIMENSIONS];
		for (String word : text.toLowerCase().split("\\W+")) {
			if (word.isBlank()) {
				continue;
			}
			vector[Math.floorMod(word.hashCode(), DIMENSIONS)] += 1f;
		}
		return vector;
	}
}
