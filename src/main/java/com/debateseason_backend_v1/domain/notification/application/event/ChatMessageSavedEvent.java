package com.debateseason_backend_v1.domain.notification.application.event;

import java.time.LocalDateTime;

/**
 * 채팅 메시지가 저장됐다는 사실. 푸시 알림은 이 이벤트를 받아 비동기로 보낸다.
 *
 * 엔티티 대신 값만 담는다. 비동기 스레드에는 영속성 컨텍스트가 없어 지연 로딩을 쓸 수 없기 때문이다.
 *
 * @param chatId       저장된 채팅 id
 * @param roomId       알림 대상 방. 스레드(토론 주제) id, 스레드가 없으면 저장된 방 id
 * @param senderUserId 보낸 사람. 이 계정의 모든 기기는 받지 않는다
 * @param nickname     보낸 사람 닉네임 (서버가 프로필에서 채운 값)
 * @param content      메시지 본문
 * @param sentAt       저장 시각 (null 이면 발송 시각)
 */
public record ChatMessageSavedEvent(
	Long chatId,
	Long roomId,
	Long senderUserId,
	String nickname,
	String content,
	LocalDateTime sentAt
) {
}
