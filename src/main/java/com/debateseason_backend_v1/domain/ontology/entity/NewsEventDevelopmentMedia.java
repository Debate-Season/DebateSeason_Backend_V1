package com.debateseason_backend_v1.domain.ontology.entity;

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

/** 전개의 근거 기사 (media.id). (development_id, media_id) 유일. */
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Builder
@Entity
@Table(name = "news_event_development_media")
public class NewsEventDevelopmentMedia {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id")
	private Long id;

	@Column(name = "development_id", nullable = false)
	private Long developmentId;

	@Column(name = "media_id", nullable = false)
	private Long mediaId;
}
