package com.debateseason_backend_v1.domain.ontology.entity;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 토론 주제(chat_room) 사이 관계. 대칭 유형(related·duplicate_of)은 from &lt; to 로 정규화해 1행만 둔다.
 * narrower 는 방향이 있다: from 이 to 보다 범위를 좁힌 질문.
 */
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Builder
@Entity
@Table(name = "chat_room_relation",
	uniqueConstraints = @UniqueConstraint(name = "uk_chat_room_relation", columnNames = {"from_room_id", "to_room_id", "relation_type"}))
public class ChatRoomRelation {

	public enum Type {
		/** 같은 쟁점이 이어짐 (대칭) */
		RELATED,
		/** from 이 to 의 범위를 좁힌 질문 (방향 있음) */
		NARROWER,
		/** 사실상 같은 질문 (대칭). 기록용이라 공개하지 않는다 */
		DUPLICATE_OF;

		public boolean symmetric() {
			return this != NARROWER;
		}
	}

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id")
	private Long id;

	@Column(name = "from_room_id", nullable = false)
	private Long fromRoomId;

	@Column(name = "to_room_id", nullable = false)
	private Long toRoomId;

	@Enumerated(EnumType.STRING)
	@Column(name = "relation_type", nullable = false, length = 20)
	private Type type;

	@Column(name = "reason")
	private String reason;

	@Column(name = "proposal_id", length = 64)
	private String proposalId;

	@Column(name = "approved_by", length = 64)
	private String approvedBy;

	@Column(name = "created_at", nullable = false)
	private LocalDateTime createdAt;
}
