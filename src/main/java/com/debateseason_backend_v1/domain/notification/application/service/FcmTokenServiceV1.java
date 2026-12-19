package com.debateseason_backend_v1.domain.notification.application.service;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.debateseason_backend_v1.domain.notification.infrastructure.FcmTokenEntity;
import com.debateseason_backend_v1.domain.notification.infrastructure.FcmTokenJpaRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class FcmTokenServiceV1 {

    private final FcmTokenJpaRepository tokenRepository;

    /**
     * (userId, deviceId) 기준으로 덮어쓴다. 같은 토큰을 가진 다른 행(다른 계정, 옛 deviceId)은 지운다.
     * 한 기기에 알림이 두 번 가거나, 로그아웃한 이전 계정의 알림이 오는 것을 막는다.
     */
    @Transactional
    public void upsertToken(Long userId, String deviceId, String deviceType, String fcmToken) {
        FcmTokenEntity entity = tokenRepository.findByUserIdAndDeviceId(userId, deviceId)
                .map(existing -> {
                    existing.setFcmToken(fcmToken);
                    existing.setDeviceType(deviceType);
                    existing.setActive(true);
                    existing.setLastUsedAt(LocalDateTime.now());
                    return existing;
                })
                .orElseGet(() -> FcmTokenEntity.builder()
                        .userId(userId)
                        .deviceId(deviceId)
                        .deviceType(deviceType)
                        .fcmToken(fcmToken)
                        .active(true)
                        .lastUsedAt(LocalDateTime.now())
                        .build());
        FcmTokenEntity saved = tokenRepository.saveAndFlush(entity);
        int removed = tokenRepository.deleteOtherRowsWithToken(fcmToken, saved.getId());
        log.info("Upserted FCM token for userId={}, deviceId={} (removed {} duplicate rows)", userId, deviceId, removed);
    }

    @Transactional
    public void deleteToken(Long userId, String deviceId) {
        tokenRepository.deleteByUserIdAndDeviceId(userId, deviceId);
        log.info("Deleted FCM token for userId={}, deviceId={}", userId, deviceId);
    }

    /** 회원 탈퇴: 그 계정의 모든 기기 토큰을 지운다. */
    @Transactional
    public void deleteAllForUser(Long userId) {
        int removed = tokenRepository.deleteAllByUserId(userId);
        log.info("Deleted {} FCM tokens for withdrawn userId={}", removed, userId);
    }

    /** FCM 이 무효라고 응답한 토큰을 지운다. */
    @Transactional
    public void deleteInvalidTokens(Collection<String> fcmTokens) {
        if (fcmTokens.isEmpty()) {
            return;
        }
        int removed = tokenRepository.deleteByFcmTokenIn(fcmTokens);
        log.info("Deleted {} invalid FCM tokens", removed);
    }

    @Transactional(readOnly = true)
    public List<FcmTokenEntity> findActiveTokens(Collection<Long> userIds) {
        if (userIds.isEmpty()) {
            return List.of();
        }
        return tokenRepository.findByUserIdInAndActiveTrue(userIds);
    }
}
