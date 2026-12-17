package com.debateseason_backend_v1.domain.notification.application.service;

import java.time.Instant;
import java.util.List;

import com.google.firebase.messaging.AndroidConfig;
import com.google.firebase.messaging.AndroidNotification;
import com.google.firebase.messaging.ApnsConfig;
import com.google.firebase.messaging.Aps;
import com.google.firebase.messaging.MulticastMessage;
import com.google.firebase.messaging.Notification;

/**
 * 채팅 푸시 한 건의 모양을 만든다.
 *
 * notification 블록에 서버가 실제 문구를 채운다. 앱이 백그라운드거나 꺼져 있으면 안드로이드·iOS 모두
 * OS 가 이 문구를 그대로 띄우기 때문이다 (iOS 앱에는 아직 Notification Service Extension 이 없다).
 * 앱이 켜져 있을 때는 앱이 data 로 같은 문구를 만들어 띄운다. 두 문구는 같아야 한다.
 *
 * previewLevel 1 은 본문을 싣지 않는다. 닉네임과 메시지는 2 인 사람에게만 FCM(국외)으로 나간다.
 */
public final class ChatPushMessageFactory {

	public static final String PREVIEW_HIDDEN_BODY = "새 채팅 메시지가 있습니다.";
	public static final String DEFAULT_TITLE = "토론철";
	public static final int MAX_PREVIEW_CHARS = 100;
	static final long TTL_MILLIS = 3_600_000L;

	private ChatPushMessageFactory() {
	}

	public record Content(
		Long roomId,
		Long chatId,
		String topicTitle,
		String issueTitle,
		String nickname,
		String message,
		Instant sentAt
	) {
	}

	public static String title(Content content) {
		return isBlank(content.topicTitle()) ? DEFAULT_TITLE : content.topicTitle();
	}

	public static String body(Content content, int previewLevel) {
		if (previewLevel < 2) {
			return PREVIEW_HIDDEN_BODY;
		}
		return nullToEmpty(content.nickname()) + ": " + truncate(content.message());
	}

	public static MulticastMessage build(Content content, List<String> tokens, int previewLevel, boolean sound) {
		String collapseKey = "chat-" + content.roomId();
		Instant expiry = content.sentAt().plusMillis(TTL_MILLIS);

		Aps.Builder aps = Aps.builder()
			.setMutableContent(true)
			.setThreadId(collapseKey)
			.setCategory("CHAT");
		if (sound) {
			aps.setSound("default");
		}

		MulticastMessage.Builder builder = MulticastMessage.builder()
			.addAllTokens(tokens)
			.setNotification(Notification.builder()
				.setTitle(title(content))
				.setBody(body(content, previewLevel))
				.build())
			.putData("type", "chat")
			.putData("chatId", String.valueOf(content.roomId()))
			.putData("messageId", content.chatId() == null ? "" : String.valueOf(content.chatId()))
			.putData("topicTitle", nullToEmpty(content.topicTitle()))
			.putData("issueTitle", nullToEmpty(content.issueTitle()))
			.putData("previewLevel", String.valueOf(previewLevel))
			.putData("deeplink", "app://chat/" + content.roomId())
			.putData("sentAt", content.sentAt().toString())
			.setAndroidConfig(AndroidConfig.builder()
				.setPriority(AndroidConfig.Priority.HIGH)
				.setTtl(TTL_MILLIS)
				.setCollapseKey(collapseKey)
				.setNotification(AndroidNotification.builder()
					.setChannelId("chat")
					.setTag(collapseKey)
					.build())
				.build())
			.setApnsConfig(ApnsConfig.builder()
				.putHeader("apns-priority", "10")
				.putHeader("apns-expiration", String.valueOf(expiry.getEpochSecond()))
				.putHeader("apns-collapse-id", collapseKey)
				.setAps(aps.build())
				.build());
		if (previewLevel >= 2) {
			builder.putData("nickname", nullToEmpty(content.nickname()))
				.putData("message", truncate(content.message()));
		}
		return builder.build();
	}

	static String truncate(String message) {
		String text = nullToEmpty(message);
		if (text.codePointCount(0, text.length()) <= MAX_PREVIEW_CHARS) {
			return text;
		}
		int end = text.offsetByCodePoints(0, MAX_PREVIEW_CHARS);
		return text.substring(0, end) + "…";
	}

	private static String nullToEmpty(String value) {
		return value == null ? "" : value;
	}

	private static boolean isBlank(String value) {
		return value == null || value.isBlank();
	}
}
