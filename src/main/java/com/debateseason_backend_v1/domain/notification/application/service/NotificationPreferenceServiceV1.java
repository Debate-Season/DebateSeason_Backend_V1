package com.debateseason_backend_v1.domain.notification.application.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.debateseason_backend_v1.domain.notification.infrastructure.ChatRoomNotificationSettingEntity;
import com.debateseason_backend_v1.domain.notification.infrastructure.ChatRoomNotificationSettingJpaRepository;
import com.debateseason_backend_v1.domain.notification.infrastructure.NotificationSettingEntity;
import com.debateseason_backend_v1.domain.notification.infrastructure.NotificationSettingJpaRepository;

@Service
public class NotificationPreferenceServiceV1 {

    public static final int MIN_PREVIEW_LEVEL = 1;
    public static final int MAX_PREVIEW_LEVEL = 2;

    private final NotificationSettingJpaRepository settingRepository;
    private final ChatRoomNotificationSettingJpaRepository roomSettingRepository;
    private final int defaultPreviewLevel;

    public NotificationPreferenceServiceV1(
            NotificationSettingJpaRepository settingRepository,
            ChatRoomNotificationSettingJpaRepository roomSettingRepository,
            @Value("${notification.chat.default-preview-level:1}") int defaultPreviewLevel) {
        this.settingRepository = settingRepository;
        this.roomSettingRepository = roomSettingRepository;
        this.defaultPreviewLevel = clampPreviewLevel(defaultPreviewLevel);
    }

    /** 설정 행이 없는 사용자의 기본값. 저장하지는 않는다. */
    public NotificationSettingEntity defaultSetting(Long userId) {
        return NotificationSettingEntity.builder()
                .userId(userId)
                .chatNotificationEnabled(true)
                .soundEnabled(true)
                .vibrationEnabled(true)
                .previewLevel(defaultPreviewLevel)
                .build();
    }

    // 행이 없으면 만들기 때문에 쓰기 트랜잭션이어야 한다 (readOnly 면 첫 조회의 INSERT 가 실패한다).
    @Transactional
    public NotificationSettingEntity getOrCreateUserSetting(Long userId) {
        return settingRepository.findById(userId)
                .orElseGet(() -> settingRepository.save(defaultSetting(userId)));
    }

    /**
     * 전체 알림 설정 갱신. previewLevel 이 null 이면 바꾸지 않는다.
     */
    @Transactional
    public NotificationSettingEntity updateUserSetting(Long userId, boolean chatEnabled, boolean sound, Integer previewLevel) {
        NotificationSettingEntity setting = getOrCreateUserSetting(userId);
        setting.setChatNotificationEnabled(chatEnabled);
        setting.setSoundEnabled(sound);
        if (previewLevel != null) {
            setting.setPreviewLevel(clampPreviewLevel(previewLevel));
        }
        return setting;
    }

    @Transactional
    public ChatRoomNotificationSettingEntity updateRoomSetting(Long userId, Long chatRoomId, boolean enabled) {
        ChatRoomNotificationSettingEntity entity = roomSettingRepository.findByUserIdAndChatRoomId(userId, chatRoomId)
                .orElseGet(() -> ChatRoomNotificationSettingEntity.builder()
                        .userId(userId)
                        .chatRoomId(chatRoomId)
                        .build());
        entity.setNotificationEnabled(enabled);
        return roomSettingRepository.save(entity);
    }

    /** 방별 설정 조회. 행이 없으면 켜짐이다. */
    @Transactional(readOnly = true)
    public ChatRoomNotificationSettingEntity getRoomSetting(Long userId, Long chatRoomId) {
        return roomSettingRepository.findByUserIdAndChatRoomId(userId, chatRoomId)
                .orElseGet(() -> ChatRoomNotificationSettingEntity.builder()
                        .userId(userId)
                        .chatRoomId(chatRoomId)
                        .notificationEnabled(true)
                        .build());
    }

    static int clampPreviewLevel(int level) {
        return Math.max(MIN_PREVIEW_LEVEL, Math.min(MAX_PREVIEW_LEVEL, level));
    }
}
