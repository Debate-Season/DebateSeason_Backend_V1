package com.debateseason_backend_v1.domain.ontology.model.request;

import java.util.List;

import com.debateseason_backend_v1.domain.ontology.entity.ChatRoomRelation;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Schema(description = "토론 주제 관계 추가 — 경로의 방(from)에서 다른 방(to)으로")
public record RoomRelationAddRequest(

	@Schema(description = "파이프라인 제안 ID. 재호출 시 처음 결과를 돌려준다", example = "room-rel-20261215-01")
	@NotBlank(message = "proposalId 는 필수입니다.")
	@Size(max = 64, message = "proposalId 는 64자 이하입니다.")
	String proposalId,

	@NotEmpty(message = "relations 는 1건 이상이어야 합니다.")
	@Size(max = 50, message = "relations 는 한 번에 50건까지입니다.")
	List<@Valid Relation> relations,

	@Size(max = 255)
	String reason,

	@Size(max = 64)
	String approver
) {

	@Schema(name = "RoomRelationItem", description = "관계 1건")
	public record Relation(
		@Schema(description = "상대 방 id", example = "201")
		@NotNull(message = "toRoomId 는 필수입니다.")
		Long toRoomId,

		@Schema(description = "RELATED(대칭) · NARROWER(경로의 방이 to 보다 좁은 질문) · DUPLICATE_OF(대칭, 기록용·비공개)", example = "RELATED")
		@NotNull(message = "type 은 필수입니다.")
		ChatRoomRelation.Type type,

		@Schema(description = "관계 근거 한 줄")
		@Size(max = 255)
		String reason
	) {
	}
}
