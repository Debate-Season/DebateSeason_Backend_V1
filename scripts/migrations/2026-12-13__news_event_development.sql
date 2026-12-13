-- 2026-12-13 적용 완료 (운영 반영됨, 배포 전에 먼저 적용)
--
-- v1.5 livence 공급: 사건의 전개(후속 소식)와 그 근거 기사.
-- 타임라인 한 칸 = 굵은 사건, 후속 소식은 사건 아래 전개(날짜 + 한 문장 + 근거 기사)로 쌓는다.
-- 테이블 추가만 있다(기존 테이블 변경 없음). 롤백: 두 테이블 DROP.

CREATE TABLE IF NOT EXISTS news_event_development (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    event_id    BIGINT       NOT NULL,
    occurred_on DATE         NULL,
    text        VARCHAR(500) NOT NULL,
    sort_order  INT          NOT NULL DEFAULT 0,
    approved_by VARCHAR(64)  NULL,
    created_at  DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    KEY idx_news_event_development_event (event_id, occurred_on, sort_order)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_general_ci;

CREATE TABLE IF NOT EXISTS news_event_development_media (
    id             BIGINT NOT NULL AUTO_INCREMENT,
    development_id BIGINT NOT NULL,
    media_id       BIGINT NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_news_event_development_media (development_id, media_id),
    KEY idx_news_event_development_media_media (media_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_general_ci;
