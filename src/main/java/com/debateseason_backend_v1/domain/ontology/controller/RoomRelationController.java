package com.debateseason_backend_v1.domain.ontology.controller;

import java.util.List;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.debateseason_backend_v1.common.response.ApiResult;
import com.debateseason_backend_v1.domain.ontology.model.request.RoomRelationAddRequest;
import com.debateseason_backend_v1.domain.ontology.model.request.RoomRelationDeleteRequest;
import com.debateseason_backend_v1.domain.ontology.model.response.ChangeLogResponse;
import com.debateseason_backend_v1.domain.ontology.model.response.RelatedRoomResponse;
import com.debateseason_backend_v1.domain.ontology.model.response.RoomRelationAddResponse;
import com.debateseason_backend_v1.domain.ontology.service.RoomRelationService;
import com.debateseason_backend_v1.security.service.Actor;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/**
 * 토론 주제 사이 관계 (연관 토론). 쓰기는 ADMIN JWT 또는 서비스 키, 조회는 공개.
 * 토론방 상세(/api/v1/room)는 모바일 앱 DTO 계약이라 건드리지 않고 별도 API 로 낸다.
 */
@Tag(name = "Room Relation", description = "토론 주제 사이 관계 — 연관 토론")
@RestController
@RequiredArgsConstructor
public class RoomRelationController {

	private final RoomRelationService roomRelationService;

	@Operation(summary = "연관 토론", description = "이 토론 주제와 이어진 다른 주제. OPEN·CLOSED 만, 소속 이슈가 공개 전·보관이면 제외. "
		+ "type 은 보는 방 기준 RELATED · NARROWER(이 방이 더 좁음) · BROADER(이 방이 더 넓음). OPEN 먼저 최신순 최대 10개. 없으면 빈 배열.")
	@Parameter(name = "chatroom-id", description = "토론 주제(스레드) 방 id", required = true, example = "201")
	@GetMapping("/api/v1/room/related")
	public ApiResult<List<RelatedRoomResponse>> related(@RequestParam(name = "chatroom-id") Long chatRoomId) {
		return ApiResult.success("연관 토론을 불러왔습니다.", roomRelationService.related(chatRoomId));
	}

	@Operation(summary = "토론 주제 관계 추가", description = "경로의 방(from)에서 relations[].toRoomId 로. 한 번에 50건. "
		+ "RELATED·DUPLICATE_OF 는 대칭이라 (작은 id, 큰 id) 로 저장, NARROWER 는 경로의 방이 더 좁은 질문. "
		+ "이미 있는 관계는 건너뛰고 existingRelationIds 로 알립니다. 없는 방 404, 자기 자신·컨테이너 방 400, 아무것도 저장하지 않습니다. "
		+ "같은 proposalId 재호출은 처음 결과.")
	@PostMapping("/api/v1/admin/room/{roomId}/relations")
	public ApiResult<RoomRelationAddResponse> add(
		@PathVariable Long roomId, @Valid @RequestBody RoomRelationAddRequest request, Authentication authentication) {

		return ApiResult.success("토론 주제 관계를 추가했습니다.", roomRelationService.add(roomId, request, Actor.of(authentication)));
	}

	@Operation(summary = "토론 주제 관계 삭제", description = "관계 1건을 지웁니다. 지운 내용은 변경 이력 before 에 남습니다.")
	@DeleteMapping("/api/v1/admin/room-relation/{relationId}")
	public ApiResult<ChangeLogResponse> delete(
		@PathVariable Long relationId, @Valid @RequestBody(required = false) RoomRelationDeleteRequest request,
		Authentication authentication) {

		return ApiResult.success("토론 주제 관계를 삭제했습니다.", roomRelationService.delete(relationId, request, Actor.of(authentication)));
	}
}
