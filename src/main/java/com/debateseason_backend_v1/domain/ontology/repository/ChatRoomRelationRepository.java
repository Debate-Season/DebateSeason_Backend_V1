package com.debateseason_backend_v1.domain.ontology.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.debateseason_backend_v1.domain.ontology.entity.ChatRoomRelation;

public interface ChatRoomRelationRepository extends JpaRepository<ChatRoomRelation, Long> {

	Optional<ChatRoomRelation> findByFromRoomIdAndToRoomIdAndType(Long fromRoomId, Long toRoomId, ChatRoomRelation.Type type);

	List<ChatRoomRelation> findByFromRoomIdOrToRoomId(Long fromRoomId, Long toRoomId);
}
