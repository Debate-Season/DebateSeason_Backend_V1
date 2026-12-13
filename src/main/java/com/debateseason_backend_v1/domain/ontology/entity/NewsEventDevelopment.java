package com.debateseason_backend_v1.domain.ontology.entity;

import java.time.LocalDate;
import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 사건의 전개 (후속 소식). 타임라인 한 칸은 굵은 사건이고, 그 뒤의 소식은 사건 아래 전개로 쌓는다.
 * 날짜 + 한 문장 + 근거 기사({@link NewsEventDevelopmentMedia}). 생성·문장은 데이터 쪽(livence)이 쓴다.
 */
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Builder
@Entity
@Table(name = "news_event_development")
public class NewsEventDevelopment {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id")
	private Long id;

	@Column(name = "event_id", nullable = false)
	private Long eventId;

	// 전개 날짜. 모르면 null (사건 안에서 뒤로).
	@Column(name = "occurred_on")
	private LocalDate occurredOn;

	@Column(name = "text", nullable = false, length = 500)
	private String text;

	// 같은 날짜 안의 순서. 요청 순서대로 0, 1, 2…
	@Column(name = "sort_order", nullable = false)
	private int sortOrder;

	@Column(name = "approved_by", length = 64)
	private String approvedBy;

	@Column(name = "created_at", nullable = false)
	private LocalDateTime createdAt;
}
