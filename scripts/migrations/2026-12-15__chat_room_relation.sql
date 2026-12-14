-- 2026-12-15 토론 주제(chat_room) 사이 관계 — 웹 "연관 토론" (데이터 쪽 livence 그래프가 공급)
-- 2026-12-15 적용 완료 (운영 반영됨, 배포 전에 먼저 적용). prod ddl-auto=none.
-- related·duplicate_of 는 대칭이라 (작은 id, 큰 id) 로 정규화해 1행만 저장. narrower 는 from 이 to 보다 좁은 질문.
CREATE TABLE IF NOT EXISTS chat_room_relation (
  id            BIGINT       NOT NULL AUTO_INCREMENT,
  from_room_id  BIGINT       NOT NULL,
  to_room_id    BIGINT       NOT NULL,
  relation_type VARCHAR(20)  NOT NULL,
  reason        VARCHAR(255) NULL,
  proposal_id   VARCHAR(64)  NULL,
  approved_by   VARCHAR(64)  NULL,
  created_at    DATETIME(6)  NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_chat_room_relation (from_room_id, to_room_id, relation_type),
  KEY idx_chat_room_relation_to (to_room_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;
