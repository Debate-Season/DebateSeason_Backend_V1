package com.debateseason_backend_v1.domain.notification.infrastructure;

import jakarta.persistence.*;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "notification_setting")
public class NotificationSettingEntity {

    @Id
    @Column(name = "user_id")
    private Long userId;

    @Column(name = "chat_notification_enabled", nullable = false)
    @Builder.Default
    private boolean chatNotificationEnabled = true;

    // iOS 알림 소리(aps.sound). 안드로이드는 OS 알림 채널 설정을 따른다.
    @Column(name = "sound_enabled", nullable = false)
    @Builder.Default
    private boolean soundEnabled = true;

    // API 에서 뺐다. 안드로이드 진동은 OS 채널 설정이 정하고 iOS 페이로드에는 진동 값이 없다.
    // 컬럼이 NOT NULL 이라 매핑만 남긴다.
    @Column(name = "vibration_enabled", nullable = false)
    @Builder.Default
    private boolean vibrationEnabled = true;

    // 알림 미리보기. 1 = "새 채팅 메시지가 있습니다.", 2 = "닉네임: 메시지". 알림을 끄려면 chatNotificationEnabled=false.
    @Column(name = "preview_level", nullable = false)
    private int previewLevel;
}
