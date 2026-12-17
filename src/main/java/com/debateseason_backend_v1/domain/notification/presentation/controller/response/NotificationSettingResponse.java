package com.debateseason_backend_v1.domain.notification.presentation.controller.response;

import com.debateseason_backend_v1.domain.notification.infrastructure.NotificationSettingEntity;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class NotificationSettingResponse {

    @Schema(description = "채팅 알림 전체 켜기/끄기", example = "true")
    private boolean chatNotificationEnabled;

    @Schema(description = "iOS 알림 소리", example = "true")
    private boolean soundEnabled;

    @Schema(description = "알림 미리보기. 1 = '새 채팅 메시지가 있습니다.', 2 = '닉네임: 메시지'", example = "1")
    private int previewLevel;

    public static NotificationSettingResponse from(NotificationSettingEntity e) {
        return NotificationSettingResponse.builder()
                .chatNotificationEnabled(e.isChatNotificationEnabled())
                .soundEnabled(e.isSoundEnabled())
                .previewLevel(e.getPreviewLevel())
                .build();
    }
}
