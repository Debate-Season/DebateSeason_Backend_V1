package com.debateseason_backend_v1.domain.notification.application.service;

import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

import com.debateseason_backend_v1.domain.notification.application.event.ChatMessageSavedEvent;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * 채팅 저장 이벤트를 받아 푸시를 보낸다.
 *
 * 트랜잭션 안에서 발행되면 커밋 뒤에 보낸다(롤백된 메시지는 알림도 없다). 지금 채팅 저장은 트랜잭션 밖이라
 * fallbackExecution 으로 바로 실행된다. 발송은 notificationExecutor 스레드에서 돌아 채팅 응답을 막지 않는다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ChatPushEventListener {

	private final NotificationServiceV1 notificationService;

	@Async("notificationExecutor")
	@TransactionalEventListener(fallbackExecution = true)
	public void onChatMessageSaved(ChatMessageSavedEvent event) {
		try {
			notificationService.sendChatMessageNotification(event);
		} catch (RuntimeException e) {
			log.error("Chat push failed for roomId={}: {}", event.roomId(), e.getMessage(), e);
		}
	}
}
