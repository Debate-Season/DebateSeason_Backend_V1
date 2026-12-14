package com.debateseason_backend_v1.domain.ontology.model.response;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "토론 주제 관계 추가 결과")
public record RoomRelationAddResponse(
	@Schema(description = "새로 만든 관계 id")
	List<Long> relationIds,
	@Schema(description = "이미 있던 관계 id (중복은 건너뜀)")
	List<Long> existingRelationIds,
	@Schema(description = "false 면 같은 proposalId 의 재호출이라 처음 결과를 돌려준 것")
	boolean created
) {
}
