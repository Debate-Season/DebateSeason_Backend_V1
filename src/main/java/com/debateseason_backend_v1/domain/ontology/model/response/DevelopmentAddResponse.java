package com.debateseason_backend_v1.domain.ontology.model.response;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "전개 추가 결과")
public record DevelopmentAddResponse(

	@Schema(description = "요청 순서대로의 전개 id")
	List<Long> developmentIds,

	@Schema(description = "같은 proposalId 재호출이면 false")
	boolean created
) {
}
