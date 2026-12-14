package com.debateseason_backend_v1.domain.ontology.model.response;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "연관 토론 1건")
public record RelatedRoomResponse(
	Long roomId,
	String title,
	@Schema(description = "보는 방 기준 관계: RELATED · NARROWER(보는 방이 더 좁음) · BROADER(보는 방이 더 넓음)", example = "RELATED")
	String type,
	Long issueId,
	String issueTitle,
	@Schema(description = "OPEN 또는 CLOSED")
	String status
) {
}
