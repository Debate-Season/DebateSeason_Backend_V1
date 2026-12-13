package com.debateseason_backend_v1.domain.ontology.model.request;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

@Schema(description = "사건 공유 — 이미 있는 사건을 이 이슈에도 연결한다. 사건은 새로 만들지 않는다")
public record EventAttachRequest(

	@Schema(description = "파이프라인 제안 ID. 재호출 시 처음 결과를 돌려준다", example = "event-attach-20261212-01")
	@NotBlank(message = "proposalId 는 필수입니다.")
	@Size(max = 64, message = "proposalId 는 64자 이하입니다.")
	String proposalId,

	@Schema(description = "연결할 사건 id. 병합으로 흡수된 사건은 409", example = "[12, 15]")
	@NotEmpty(message = "eventIds 는 1건 이상이어야 합니다.")
	@Size(max = 50, message = "eventIds 는 한 번에 50건까지입니다.")
	List<Long> eventIds,

	@Size(max = 255)
	String reason,

	@Size(max = 64)
	String approver
) {
}
