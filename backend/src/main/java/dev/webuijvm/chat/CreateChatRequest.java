package dev.webuijvm.chat;

record CreateChatRequest(String title) {

	static final String DEFAULT_TITLE = "New chat";

	String titleOrDefault() {
		return (title == null || title.isBlank()) ? DEFAULT_TITLE : title;
	}
}
