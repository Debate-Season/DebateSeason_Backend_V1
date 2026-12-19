-- v1.4.9 채팅 푸시(FCM) 발송 — Expand (기존 데이터 무영향)
-- 알림 테이블 3개가 없으면 만들고, notification_setting 에 미리보기 단계(preview_level) 컬럼을 더한다.
-- prod 는 ddl-auto: none 이라 이 스크립트를 먼저 적용해야 한다. 테이블이 없으면 푸시 수신자 판정이 실패한다.
-- 적용: 백엔드 배포 전 prod 선적용 (명시 승인 필요). 이미 있으면 CREATE 는 건너뛴다.

CREATE TABLE IF NOT EXISTS fcm_token (
    id            BIGINT        NOT NULL AUTO_INCREMENT,
    user_id       BIGINT        NOT NULL,
    fcm_token     VARCHAR(4096) NOT NULL,
    device_type   VARCHAR(20)   NOT NULL,
    device_id     VARCHAR(255)  NULL,
    is_active     BIT(1)        NOT NULL,
    created_at    DATETIME(6)   NULL,
    updated_at    DATETIME(6)   NULL,
    last_used_at  DATETIME(6)   NULL,
    PRIMARY KEY (id),
    KEY idx_fcm_token_user (user_id),
    KEY idx_fcm_token_token (fcm_token(255))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS notification_setting (
    user_id                   BIGINT  NOT NULL,
    chat_notification_enabled BIT(1)  NOT NULL,
    sound_enabled             BIT(1)  NOT NULL,
    vibration_enabled         BIT(1)  NOT NULL,
    preview_level             INT     NOT NULL DEFAULT 1,
    PRIMARY KEY (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 테이블이 이미 있던 경우: 컬럼만 더한다. 기존 행은 1(본문 숨김)이 된다.
ALTER TABLE notification_setting ADD COLUMN IF NOT EXISTS preview_level INT NOT NULL DEFAULT 1;

CREATE TABLE IF NOT EXISTS chatroom_notification_setting (
    user_id              BIGINT NOT NULL,
    chat_room_id         BIGINT NOT NULL,
    notification_enabled BIT(1) NOT NULL,
    PRIMARY KEY (user_id, chat_room_id),
    KEY idx_chatroom_notification_room (chat_room_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- fcm_token 이 이미 있던 경우 인덱스가 없을 수 있다 (MariaDB 10.5+).
CREATE INDEX IF NOT EXISTS idx_fcm_token_user ON fcm_token (user_id);
CREATE INDEX IF NOT EXISTS idx_fcm_token_token ON fcm_token (fcm_token(255));

-- 되돌리기: ALTER TABLE notification_setting DROP COLUMN preview_level;
-- (새로 만든 테이블은 비어 있으면 DROP TABLE 해도 된다)
