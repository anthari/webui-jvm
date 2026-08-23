package dev.webuijvm.rag;

import java.io.IOException;
import java.util.List;
import java.util.UUID;
import org.springframework.ai.document.Document;
import org.springframework.ai.reader.tika.TikaDocumentReader;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
class KnowledgeController {

	private final VectorStore vectorStore;

	KnowledgeController(VectorStore vectorStore) {
		this.vectorStore = vectorStore;
	}

	@PostMapping(value = "/api/knowledge", consumes = "multipart/form-data")
	ResponseEntity<Void> upload(JwtAuthenticationToken auth, @RequestParam("file") MultipartFile file) throws IOException {
		UUID ownerId = UUID.fromString(auth.getToken().getClaimAsString("userId"));
		String filename = file.getOriginalFilename() == null ? "upload" : file.getOriginalFilename();

		Resource resource = new ByteArrayResource(file.getBytes()) {
			@Override
			public String getFilename() {
				return filename;
			}
		};

		List<Document> parsed = new TikaDocumentReader(resource).get();
		List<Document> tagged = parsed.stream()
				.map(doc -> doc.mutate()
						.metadata("ownerId", ownerId.toString())
						.metadata("filename", filename)
						.build())
				.toList();

		vectorStore.add(TokenTextSplitter.builder().build().apply(tagged));

		return ResponseEntity.status(HttpStatus.CREATED).build();
	}
}
