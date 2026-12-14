package com.debateseason_backend_v1.domain.ontology.model.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;

@Schema(description = "토론 주제 관계 삭제. 지운 내용은 변경 이력(before)에 남는다")
public record RoomRelationDeleteRequest(

	@Size(max = 255)
	String reason,

	@Size(max = 64)
	String approver
) {
}
