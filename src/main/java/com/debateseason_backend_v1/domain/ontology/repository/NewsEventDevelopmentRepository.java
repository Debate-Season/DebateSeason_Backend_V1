package com.debateseason_backend_v1.domain.ontology.repository;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.debateseason_backend_v1.domain.ontology.entity.NewsEventDevelopment;

public interface NewsEventDevelopmentRepository extends JpaRepository<NewsEventDevelopment, Long> {

	List<NewsEventDevelopment> findByEventIdIn(Collection<Long> eventIds);

	int countByEventId(Long eventId);
}
