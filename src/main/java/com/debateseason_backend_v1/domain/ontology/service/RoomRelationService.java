package com.debateseason_backend_v1.domain.ontology.service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.debateseason_backend_v1.common.exception.CustomException;
import com.debateseason_backend_v1.common.exception.ErrorCode;
import com.debateseason_backend_v1.domain.chatroom.domain.ChatRoomStatus;
import com.debateseason_backend_v1.domain.chatroom.domain.ChatRoomType;
import com.debateseason_backend_v1.domain.issue.infrastructure.entity.IssueEntity;
import com.debateseason_backend_v1.domain.issue.model.IssueStatus;
import com.debateseason_backend_v1.domain.ontology.entity.AdminChangeLog;
import com.debateseason_backend_v1.domain.ontology.entity.AdminChangeLog.Action;
import com.debateseason_backend_v1.domain.ontology.entity.ChatRoomRelation;
import com.debateseason_backend_v1.domain.ontology.model.request.RoomRelationAddRequest;
import com.debateseason_backend_v1.domain.ontology.model.request.RoomRelationDeleteRequest;
import com.debateseason_backend_v1.domain.ontology.model.response.ChangeLogResponse;
import com.debateseason_backend_v1.domain.ontology.model.response.RelatedRoomResponse;
import com.debateseason_backend_v1.domain.ontology.model.response.RoomRelationAddResponse;
import com.debateseason_backend_v1.domain.ontology.repository.AdminChangeLogRepository;
import com.debateseason_backend_v1.domain.ontology.repository.ChatRoomRelationRepository;
import com.debateseason_backend_v1.domain.repository.ChatRoomRepository;
import com.debateseason_backend_v1.domain.repository.entity.ChatRoom;

import lombok.RequiredArgsConstructor;

/**
 * 토론 주제(chat_room) 사이 관계 — 웹 "연관 토론". 쓰기는 데이터 쪽(livence)이 서비스 키로 부른다.
 * 대칭 유형(RELATED·DUPLICATE_OF)은 (작은 id, 큰 id) 로 정규화해 저장하고 조회 때 양방향을 본다.
 * NARROWER 는 방향 그대로 저장하고, 공개 응답에서는 보는 방 기준으로 NARROWER/BROADER 로 바꿔 낸다.
 */
@Service
@RequiredArgsConstructor
public class RoomRelationService {

	private static final String CHAT_ROOM = "CHAT_ROOM";
	private static final String ROOM_RELATION = "ROOM_RELATION";
	static final int PUBLIC_LIMIT = 10;

	private final ChatRoomRelationRepository relationRepository;
	private final ChatRoomRepository chatRoomRepository;
	private final AdminChangeLogRepository changeLogRepository;
	private final ChangeLogWriter changeLog;

	/** 관계를 붙인다. 없는 방이 하나라도 있으면 404, 자기 자신·컨테이너 방이면 400 이고 아무것도 저장하지 않는다. */
	@Transactional
	public RoomRelationAddResponse add(Long roomId, RoomRelationAddRequest request, String decidedBy) {
		Optional<AdminChangeLog> done = changeLogRepository.findByProposalIdAndAction(request.proposalId(), Action.ROOM_RELATION_ADD);
		if (done.isPresent()) {
			var after = changeLog.read(done.get().getAfterValue());
			return new RoomRelationAddResponse(longs(after.path("relationIds")), longs(after.path("existingRelationIds")), false);
		}
		Set<Long> roomIds = new LinkedHashSet<>();
		roomIds.add(roomId);
		for (RoomRelationAddRequest.Relation item : request.relations()) {
			if (roomId.equals(item.toRoomId())) {
				throw new CustomException(ErrorCode.BAD_REQUEST, "자기 자신과는 관계를 맺을 수 없습니다. roomId: " + roomId);
			}
			roomIds.add(item.toRoomId());
		}
		Map<Long, ChatRoom> rooms = chatRoomRepository.findAllById(roomIds).stream()
			.collect(Collectors.toMap(ChatRoom::getId, Function.identity()));
		for (Long id : roomIds) {
			ChatRoom room = rooms.get(id);
			if (room == null) {
				throw new CustomException(ErrorCode.NOT_FOUND_CHATROOM, "토론 주제를 찾을 수 없습니다. roomId: " + id);
			}
			if (room.getRoomType() == ChatRoomType.CONTAINER) {
				throw new CustomException(ErrorCode.BAD_REQUEST, "컨테이너 방은 토론 주제가 아니라 관계를 맺을 수 없습니다. roomId: " + id);
			}
		}

		LocalDateTime now = LocalDateTime.now();
		List<Long> created = new ArrayList<>();
		List<Long> existing = new ArrayList<>();
		Set<String> seen = new LinkedHashSet<>();
		for (RoomRelationAddRequest.Relation item : request.relations()) {
			long from = roomId;
			long to = item.toRoomId();
			if (item.type().symmetric() && from > to) {
				long t = from;
				from = to;
				to = t;
			}
			if (!seen.add(from + ":" + to + ":" + item.type())) {
				continue;
			}
			Optional<ChatRoomRelation> have = relationRepository.findByFromRoomIdAndToRoomIdAndType(from, to, item.type());
			if (have.isPresent()) {
				existing.add(have.get().getId());
				continue;
			}
			ChatRoomRelation saved = relationRepository.save(ChatRoomRelation.builder()
				.fromRoomId(from)
				.toRoomId(to)
				.type(item.type())
				.reason(item.reason())
				.proposalId(request.proposalId())
				.approvedBy(request.approver())
				.createdAt(now)
				.build());
			created.add(saved.getId());
		}
		changeLog.record(Action.ROOM_RELATION_ADD, CHAT_ROOM, roomId, null,
			Map.of("relationIds", created, "existingRelationIds", existing),
			request.reason(), request.proposalId(), decidedBy, request.approver());
		return new RoomRelationAddResponse(created, existing, true);
	}

	/** 관계 1건을 지운다. 지운 내용은 변경 이력 before 에 남는다. 없는 id 는 404. */
	@Transactional
	public ChangeLogResponse delete(Long relationId, RoomRelationDeleteRequest request, String decidedBy) {
		ChatRoomRelation relation = relationRepository.findById(relationId)
			.orElseThrow(() -> new CustomException(ErrorCode.NOT_FOUND_ROOM_RELATION));
		Map<String, Object> before = new LinkedHashMap<>();
		before.put("fromRoomId", relation.getFromRoomId());
		before.put("toRoomId", relation.getToRoomId());
		before.put("type", relation.getType().name());
		before.put("reason", relation.getReason());
		before.put("proposalId", relation.getProposalId());
		relationRepository.delete(relation);
		AdminChangeLog log = changeLog.record(Action.ROOM_RELATION_DELETE, ROOM_RELATION, relationId, before, null,
			request == null ? null : request.reason(), null, decidedBy, request == null ? null : request.approver());
		return new ChangeLogResponse(log.getId(), true);
	}

	/**
	 * 연관 토론 (공개). OPEN·CLOSED 방만, 소속 이슈가 DRAFT·ARCHIVED 면 뺀다. DUPLICATE_OF 는 기록용이라 내지 않는다.
	 * OPEN 먼저, 그다음 최신순, 최대 10개. 없는 방은 404.
	 */
	@Transactional(readOnly = true)
	public List<RelatedRoomResponse> related(Long roomId) {
		if (!chatRoomRepository.existsById(roomId)) {
			throw new CustomException(ErrorCode.NOT_FOUND_CHATROOM);
		}
		// 상대 방 id → 보는 방 기준 유형. 같은 상대와 여러 유형이면 먼저 본 것(RELATED 우선)을 쓴다.
		Map<Long, String> typeByRoom = new LinkedHashMap<>();
		relationRepository.findByFromRoomIdOrToRoomId(roomId, roomId).stream()
			.filter(r -> r.getType() != ChatRoomRelation.Type.DUPLICATE_OF)
			.sorted(Comparator.comparing(ChatRoomRelation::getType))
			.forEach(r -> {
				boolean outgoing = r.getFromRoomId().equals(roomId);
				Long other = outgoing ? r.getToRoomId() : r.getFromRoomId();
				String type = r.getType() == ChatRoomRelation.Type.RELATED ? "RELATED" : (outgoing ? "NARROWER" : "BROADER");
				typeByRoom.putIfAbsent(other, type);
			});
		if (typeByRoom.isEmpty()) {
			return List.of();
		}
		return chatRoomRepository.findAllById(typeByRoom.keySet()).stream()
			.filter(RoomRelationService::isPublic)
			.sorted(Comparator.comparing((ChatRoom r) -> r.getStatus() != ChatRoomStatus.OPEN)
				.thenComparing(ChatRoom::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder()))
				.thenComparing(ChatRoom::getId, Comparator.reverseOrder()))
			.limit(PUBLIC_LIMIT)
			.map(r -> new RelatedRoomResponse(r.getId(), r.getTitle(), typeByRoom.get(r.getId()),
				r.getIssueEntity().getId(), r.getIssueEntity().getTitle(), r.getStatus().name()))
			.toList();
	}

	private static boolean isPublic(ChatRoom room) {
		if (room.getStatus() != ChatRoomStatus.OPEN && room.getStatus() != ChatRoomStatus.CLOSED) {
			return false;
		}
		if (room.getRoomType() == ChatRoomType.CONTAINER) {
			return false;
		}
		IssueEntity issue = room.getIssueEntity();
		return issue != null && issue.getStatus() != IssueStatus.DRAFT && issue.getStatus() != IssueStatus.ARCHIVED;
	}

	private static List<Long> longs(com.fasterxml.jackson.databind.JsonNode node) {
		List<Long> ids = new ArrayList<>();
		node.forEach(n -> ids.add(n.asLong()));
		return ids;
	}
}
