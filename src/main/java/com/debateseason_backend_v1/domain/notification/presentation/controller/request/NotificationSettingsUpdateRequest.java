package com.debateseason_backend_v1.domain.notification.presentation.controller.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
public class NotificationSettingsUpdateRequest {

    @Schema(description = "채팅 알림 전체 켜기/끄기. false 면 어떤 채팅 푸시도 보내지 않는다.", example = "true")
    @NotNull
    private Boolean chatNotificationEnabled;

    @Schema(description = "iOS 알림 소리. 안드로이드는 OS 알림 채널 설정을 따른다.", example = "true")
    @NotNull
    private Boolean soundEnabled;

    @Schema(description = "알림 미리보기. 1 = '새 채팅 메시지가 있습니다.', 2 = '닉네임: 메시지'. 생략하면 그대로 둔다.",
            example = "1", allowableValues = {"1", "2"})
    @Min(1)
    @Max(2)
    private Integer previewLevel;
}
