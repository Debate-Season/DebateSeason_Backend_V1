package com.debateseason_backend_v1.domain.notification.application.service;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.debateseason_backend_v1.domain.notification.application.event.ChatMessageSavedEvent;
import com.debateseason_backend_v1.domain.notification.infrastructure.ChatRoomNotificationSettingEntity;
import com.debateseason_backend_v1.domain.notification.infrastructure.ChatRoomNotificationSettingJpaRepository;
import com.debateseason_backend_v1.domain.notification.infrastructure.NotificationSettingEntity;
import com.debateseason_backend_v1.domain.notification.infrastructure.NotificationSettingJpaRepository;
import com.debateseason_backend_v1.domain.repository.ChatRoomRepository;
import com.debateseason_backend_v1.domain.repository.UserChatRoomRepository;
import com.debateseason_backend_v1.domain.repository.entity.ChatRoom;
import com.debateseason_backend_v1.domain.user.domain.UserStatus;

import lombok.RequiredArgsConstructor;

/**
 * 채팅 푸시를 받을 사람과 알림에 쓸 제목을 정한다.
 *
 * 받는 사람: 그 토론 주제(스레드)에서 찬성 또는 반대에 투표한 활성 회원.
 * 중립·미투표·탈퇴(대기 포함) 회원과 보낸 사람 계정은 빠진다. 전체 알림이나 이 방 알림을 끈 사람도 빠진다.
 * 투표가 없는 컨테이너 '전체' 발언은 받는 사람이 없다.
 */
@Component
@RequiredArgsConstructor
public class ChatPushRecipientResolver {

	static final List<String> VOTED_OPINIONS = List.of("AGREE", "DISAGREE");

	private final UserChatRoomRepository userChatRoomRepository;
	private final ChatRoomRepository chatRoomRepository;
	private final NotificationSettingJpaRepository settingRepository;
	private final ChatRoomNotificationSettingJpaRepository roomSettingRepository;
	private final NotificationPreferenceServiceV1 preferenceService;

	public record Recipient(Long userId, int previewLevel, boolean soundEnabled) {
	}

	public record Plan(String topicTitle, String issueTitle, List<Recipient> recipients) {
		public static final Plan EMPTY = new Plan("", "", List.of());
	}

	@Transactional(readOnly = true)
	public Plan resolve(ChatMessageSavedEvent event) {
		Long roomId = event.roomId();
		List<Long> candidates = userChatRoomRepository.findByChatRoom_IdAndOpinionIn(roomId, VOTED_OPINIONS).stream()
			.filter(vote -> vote.getUser() != null && vote.getUser().getStatus() == UserStatus.ACTIVE)
			.map(vote -> vote.getUser().getId())
			.filter(userId -> !Objects.equals(userId, event.senderUserId()))
			.distinct()
			.toList();
		if (candidates.isEmpty()) {
			return Plan.EMPTY;
		}

		Map<Long, NotificationSettingEntity> settings = settingRepository.findAllById(candidates).stream()
			.collect(Collectors.toMap(NotificationSettingEntity::getUserId, Function.identity()));
		Map<Long, Boolean> roomEnabled = roomSettingRepository.findByChatRoomIdAndUserIdIn(roomId, candidates).stream()
			.collect(Collectors.toMap(ChatRoomNotificationSettingEntity::getUserId,
				ChatRoomNotificationSettingEntity::isNotificationEnabled));

		List<Recipient> recipients = candidates.stream()
			.map(userId -> settings.getOrDefault(userId, preferenceService.defaultSetting(userId)))
			.filter(NotificationSettingEntity::isChatNotificationEnabled)
			.filter(setting -> roomEnabled.getOrDefault(setting.getUserId(), true))
			.map(setting -> new Recipient(setting.getUserId(),
				NotificationPreferenceServiceV1.clampPreviewLevel(setting.getPreviewLevel()),
				setting.isSoundEnabled()))
			.toList();
		if (recipients.isEmpty()) {
			return Plan.EMPTY;
		}

		ChatRoom room = chatRoomRepository.findById(roomId).orElse(null);
		String topicTitle = room == null || room.getTitle() == null ? "" : room.getTitle();
		String issueTitle = room == null || room.getIssueEntity() == null || room.getIssueEntity().getTitle() == null
			? "" : room.getIssueEntity().getTitle();
		return new Plan(topicTitle, issueTitle, recipients);
	}
}
