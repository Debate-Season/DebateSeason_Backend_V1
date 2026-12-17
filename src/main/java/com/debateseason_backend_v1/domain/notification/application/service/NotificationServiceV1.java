package com.debateseason_backend_v1.domain.notification.application.service;

import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import com.debateseason_backend_v1.domain.notification.application.event.ChatMessageSavedEvent;
import com.debateseason_backend_v1.domain.notification.infrastructure.FcmTokenEntity;
import com.google.firebase.messaging.BatchResponse;
import com.google.firebase.messaging.FirebaseMessaging;
import com.google.firebase.messaging.FirebaseMessagingException;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * 채팅 푸시 발송.
 *
 * 순서: 받는 사람 결정 → 사람·방 단위 묶음(throttle) → 기기 토큰 조회 → (미리보기 단계, 소리) 묶음별 발송
 * → FCM 이 무효라고 답한 토큰 삭제.
 * firebase.enabled=false 면 FirebaseMessaging 빈이 없어 아무것도 하지 않는다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationServiceV1 {

    private static final int MULTICAST_LIMIT = 500;

    private final ObjectProvider<FirebaseMessaging> firebaseMessagingProvider;
    private final FcmTokenServiceV1 tokenService;
    private final ChatPushRecipientResolver recipientResolver;
    private final ChatPushThrottle throttle;

    private record Group(int previewLevel, boolean sound) {
    }

    public void sendChatMessageNotification(ChatMessageSavedEvent event) {
        FirebaseMessaging firebaseMessaging = firebaseMessagingProvider.getIfAvailable();
        if (firebaseMessaging == null) {
            log.debug("FirebaseMessaging not configured; skipping FCM send.");
            return;
        }

        ChatPushRecipientResolver.Plan plan = recipientResolver.resolve(event);
        long now = System.currentTimeMillis();
        List<ChatPushRecipientResolver.Recipient> recipients = plan.recipients().stream()
                .filter(r -> throttle.tryAcquire(event.roomId(), r.userId(), now))
                .toList();
        if (recipients.isEmpty()) {
            log.debug("No push recipients for roomId={}", event.roomId());
            return;
        }

        Map<Long, ChatPushRecipientResolver.Recipient> byUser = recipients.stream()
                .collect(Collectors.toMap(ChatPushRecipientResolver.Recipient::userId, r -> r));
        Map<Group, Set<String>> tokensByGroup = new LinkedHashMap<>();
        Set<String> seen = new LinkedHashSet<>();
        for (FcmTokenEntity token : tokenService.findActiveTokens(byUser.keySet())) {
            ChatPushRecipientResolver.Recipient r = byUser.get(token.getUserId());
            if (r == null || !seen.add(token.getFcmToken())) {
                continue;
            }
            tokensByGroup.computeIfAbsent(new Group(r.previewLevel(), r.soundEnabled()), g -> new LinkedHashSet<>())
                    .add(token.getFcmToken());
        }
        if (tokensByGroup.isEmpty()) {
            log.debug("No FCM tokens for push recipients (roomId={})", event.roomId());
            return;
        }

        ChatPushMessageFactory.Content content = new ChatPushMessageFactory.Content(
                event.roomId(), event.chatId(), plan.topicTitle(), plan.issueTitle(),
                event.nickname(), event.content(), sentAt(event));

        int success = 0;
        int failure = 0;
        List<String> invalidTokens = new ArrayList<>();
        for (Map.Entry<Group, Set<String>> entry : tokensByGroup.entrySet()) {
            List<String> tokens = new ArrayList<>(entry.getValue());
            for (int start = 0; start < tokens.size(); start += MULTICAST_LIMIT) {
                List<String> batch = tokens.subList(start, Math.min(start + MULTICAST_LIMIT, tokens.size()));
                try {
                    BatchResponse response = firebaseMessaging.sendEachForMulticast(ChatPushMessageFactory.build(
                            content, batch, entry.getKey().previewLevel(), entry.getKey().sound()));
                    success += response.getSuccessCount();
                    failure += response.getFailureCount();
                    invalidTokens.addAll(InvalidTokenProbe.find(batch, response));
                } catch (FirebaseMessagingException | RuntimeException e) {
                    failure += batch.size();
                    log.error("FCM send failed for roomId={}: {}", event.roomId(), e.getMessage(), e);
                }
            }
        }

        if (!invalidTokens.isEmpty()) {
            tokenService.deleteInvalidTokens(invalidTokens);
        }
        log.info("Chat push sent: roomId={}, recipients={}, success={}, failure={}, removedTokens={}",
                event.roomId(), recipients.size(), success, failure, invalidTokens.size());
    }

    private static Instant sentAt(ChatMessageSavedEvent event) {
        return event.sentAt() == null
                ? Instant.now()
                : event.sentAt().atZone(ZoneId.systemDefault()).toInstant();
    }
}
