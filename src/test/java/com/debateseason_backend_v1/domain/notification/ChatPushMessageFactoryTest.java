package com.debateseason_backend_v1.domain.notification;

import static org.assertj.core.api.Assertions.*;

import java.lang.reflect.Field;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.debateseason_backend_v1.domain.notification.application.service.ChatPushMessageFactory;
import com.google.firebase.messaging.MulticastMessage;

/**
 * 푸시 모양을 고정한다. notification 블록에는 실제 문구가 들어가야 하고(placeholder 금지),
 * 미리보기 1 단계에는 닉네임·본문이 어디에도 실리지 않아야 한다.
 */
class ChatPushMessageFactoryTest {

	private static final ChatPushMessageFactory.Content CONTENT = new ChatPushMessageFactory.Content(
		87L, 1234L, "의대 정원 확대, 찬성인가", "의대 정원", "주먹킹", "저는 찬성입니다",
		Instant.parse("2026-12-17T12:00:00Z"));

	@Test
	@DisplayName("미리보기 2: 본문은 '닉네임: 메시지', data 에 닉네임·메시지가 있다")
	void previewLevel2() throws Exception {
		assertThat(ChatPushMessageFactory.title(CONTENT)).isEqualTo("의대 정원 확대, 찬성인가");
		assertThat(ChatPushMessageFactory.body(CONTENT, 2)).isEqualTo("주먹킹: 저는 찬성입니다");

		Map<String, String> data = data(ChatPushMessageFactory.build(CONTENT, List.of("t1"), 2, true));
		assertThat(data).containsEntry("type", "chat")
			.containsEntry("chatId", "87")
			.containsEntry("messageId", "1234")
			.containsEntry("previewLevel", "2")
			.containsEntry("nickname", "주먹킹")
			.containsEntry("message", "저는 찬성입니다")
			.containsEntry("topicTitle", "의대 정원 확대, 찬성인가")
			.containsEntry("issueTitle", "의대 정원")
			.containsEntry("deeplink", "app://chat/87");
	}

	@Test
	@DisplayName("미리보기 1: 본문은 고정 문구, 닉네임·메시지는 data 에도 없다")
	void previewLevel1HidesContent() throws Exception {
		assertThat(ChatPushMessageFactory.body(CONTENT, 1)).isEqualTo("새 채팅 메시지가 있습니다.");

		Map<String, String> data = data(ChatPushMessageFactory.build(CONTENT, List.of("t1"), 1, false));
		assertThat(data).containsEntry("previewLevel", "1")
			.doesNotContainKey("nickname")
			.doesNotContainKey("message");
		assertThat(data.values()).noneMatch(v -> v.contains("저는 찬성입니다"));
	}

	@Test
	@DisplayName("제목이 없으면 '토론철', 긴 메시지는 100자에서 자른다")
	void titleFallbackAndTruncate() {
		ChatPushMessageFactory.Content noTitle = new ChatPushMessageFactory.Content(
			1L, null, "", "", "닉", "가".repeat(500), Instant.now());

		assertThat(ChatPushMessageFactory.title(noTitle)).isEqualTo("토론철");
		assertThat(ChatPushMessageFactory.body(noTitle, 2)).isEqualTo("닉: " + "가".repeat(100) + "…");
	}

	@SuppressWarnings("unchecked")
	private static Map<String, String> data(MulticastMessage message) throws Exception {
		Field field = MulticastMessage.class.getDeclaredField("data");
		field.setAccessible(true);
		return (Map<String, String>) field.get(message);
	}
}
