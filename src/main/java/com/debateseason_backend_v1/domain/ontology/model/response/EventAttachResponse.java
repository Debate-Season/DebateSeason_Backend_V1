package com.debateseason_backend_v1.domain.ontology.model.response;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "사건 공유 결과")
public record EventAttachResponse(

	@Schema(description = "이번에 새로 연결한 사건 id. 롤백은 이 목록으로 DELETE /admin/issue/{id}/events")
	List<Long> attachedEventIds,

	@Schema(description = "이미 이 이슈에 연결돼 있어 건너뛴 사건 id")
	List<Long> alreadyLinkedEventIds,

	@Schema(description = "같은 proposalId 재호출이면 false")
	boolean created
) {
}
