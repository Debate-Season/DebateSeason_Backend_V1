package com.debateseason_backend_v1.domain.notification;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.BDDMockito.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.debateseason_backend_v1.domain.issue.infrastructure.entity.IssueEntity;
import com.debateseason_backend_v1.domain.notification.application.event.ChatMessageSavedEvent;
import com.debateseason_backend_v1.domain.notification.application.service.ChatPushRecipientResolver;
import com.debateseason_backend_v1.domain.notification.application.service.ChatPushRecipientResolver.Recipient;
import com.debateseason_backend_v1.domain.notification.application.service.NotificationPreferenceServiceV1;
import com.debateseason_backend_v1.domain.notification.infrastructure.ChatRoomNotificationSettingEntity;
import com.debateseason_backend_v1.domain.notification.infrastructure.ChatRoomNotificationSettingJpaRepository;
import com.debateseason_backend_v1.domain.notification.infrastructure.NotificationSettingEntity;
import com.debateseason_backend_v1.domain.notification.infrastructure.NotificationSettingJpaRepository;
import com.debateseason_backend_v1.domain.repository.ChatRoomRepository;
import com.debateseason_backend_v1.domain.repository.UserChatRoomRepository;
import com.debateseason_backend_v1.domain.repository.entity.ChatRoom;
import com.debateseason_backend_v1.domain.repository.entity.UserChatRoom;
import com.debateseason_backend_v1.domain.user.domain.UserStatus;
import com.debateseason_backend_v1.domain.user.infrastructure.UserEntity;

/**
 * 푸시 수신자 규칙을 고정한다.
 * 찬반 투표자만 받고(중립은 쿼리 조건으로 빠진다), 보낸 사람·탈퇴 대기·알림 끈 사람은 빠진다.
 */
class ChatPushRecipientResolverTest {

	private static final Long ROOM_ID = 87L;
	private static final Long SENDER = 1L;

	private final UserChatRoomRepository userChatRoomRepository = mock(UserChatRoomRepository.class);
	private final ChatRoomRepository chatRoomRepository = mock(ChatRoomRepository.class);
	private final NotificationSettingJpaRepository settingRepository = mock(NotificationSettingJpaRepository.class);
	private final ChatRoomNotificationSettingJpaRepository roomSettingRepository =
		mock(ChatRoomNotificationSettingJpaRepository.class);
	private final NotificationPreferenceServiceV1 preferenceService =
		new NotificationPreferenceServiceV1(settingRepository, roomSettingRepository, 1);

	private final ChatPushRecipientResolver resolver = new ChatPushRecipientResolver(
		userChatRoomRepository, chatRoomRepository, settingRepository, roomSettingRepository, preferenceService);

	private static UserChatRoom vote(Long userId, UserStatus status, String opinion) {
		UserEntity user = UserEntity.builder().id(userId).status(status).build();
		return UserChatRoom.builder().user(user).opinion(opinion).build();
	}

	private static NotificationSettingEntity setting(Long userId, boolean enabled, int previewLevel, boolean sound) {
		return NotificationSettingEntity.builder()
			.userId(userId).chatNotificationEnabled(enabled).soundEnabled(sound).previewLevel(previewLevel).build();
	}

	private static ChatMessageSavedEvent event() {
		return new ChatMessageSavedEvent(100L, ROOM_ID, SENDER, "주먹킹", "안녕", LocalDateTime.now());
	}

	@Test
	@DisplayName("찬반 투표자 중 보낸 사람·탈퇴 대기·전체 알림 끔·방 알림 끔을 뺀다")
	void filtersRecipients() {
		given(userChatRoomRepository.findByChatRoom_IdAndOpinionIn(eq(ROOM_ID), eq(List.of("AGREE", "DISAGREE"))))
			.willReturn(List.of(
				vote(SENDER, UserStatus.ACTIVE, "AGREE"),
				vote(2L, UserStatus.ACTIVE, "DISAGREE"),
				vote(3L, UserStatus.WITHDRAWAL_PENDING, "AGREE"),
				vote(4L, UserStatus.ACTIVE, "AGREE"),
				vote(5L, UserStatus.ACTIVE, "AGREE"),
				vote(6L, UserStatus.ACTIVE, "DISAGREE")));
		given(settingRepository.findAllById(anyIterable())).willReturn(List.of(
			setting(4L, false, 2, true),
			setting(6L, true, 2, false)));
		given(roomSettingRepository.findByChatRoomIdAndUserIdIn(eq(ROOM_ID), anyCollection())).willReturn(List.of(
			ChatRoomNotificationSettingEntity.builder().userId(5L).chatRoomId(ROOM_ID).notificationEnabled(false).build()));
		IssueEntity issue = IssueEntity.builder().title("의대 정원").build();
		given(chatRoomRepository.findById(ROOM_ID)).willReturn(Optional.of(
			ChatRoom.builder().id(ROOM_ID).title("찬성인가").issueEntity(issue).build()));

		ChatPushRecipientResolver.Plan plan = resolver.resolve(event());

		// 2 = 설정 없음 → 기본값(미리보기 1, 소리 켜짐), 6 = 미리보기 2, 소리 꺼짐
		assertThat(plan.recipients()).containsExactly(
			new Recipient(2L, 1, true),
			new Recipient(6L, 2, false));
		assertThat(plan.topicTitle()).isEqualTo("찬성인가");
		assertThat(plan.issueTitle()).isEqualTo("의대 정원");
	}

	@Test
	@DisplayName("투표자가 없으면(컨테이너 '전체' 발언 포함) 아무도 받지 않는다")
	void noVotersNoRecipients() {
		given(userChatRoomRepository.findByChatRoom_IdAndOpinionIn(eq(ROOM_ID), anyCollection())).willReturn(List.of());

		assertThat(resolver.resolve(event()).recipients()).isEmpty();
		verifyNoInteractions(settingRepository, chatRoomRepository);
	}
}
