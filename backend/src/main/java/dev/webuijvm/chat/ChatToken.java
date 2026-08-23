package dev.webuijvm.chat;

import java.util.List;

/**
 * {@code citations} is only ever populated on the final ({@code done=true})
 * frame — no point repeating it on every token.
 */
record ChatToken(String content, boolean done, List<String> citations) {

	static ChatToken chunk(String content) {
		return new ChatToken(content, false, List.of());
	}

	static ChatToken done(List<String> citations) {
		return new ChatToken("", true, citations);
	}
}
