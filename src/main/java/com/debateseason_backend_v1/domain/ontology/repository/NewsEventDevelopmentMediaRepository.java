package com.debateseason_backend_v1.domain.ontology.repository;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.debateseason_backend_v1.domain.ontology.entity.NewsEventDevelopmentMedia;

public interface NewsEventDevelopmentMediaRepository extends JpaRepository<NewsEventDevelopmentMedia, Long> {

	List<NewsEventDevelopmentMedia> findByDevelopmentId(Long developmentId);

	List<NewsEventDevelopmentMedia> findByDevelopmentIdIn(Collection<Long> developmentIds);
}
