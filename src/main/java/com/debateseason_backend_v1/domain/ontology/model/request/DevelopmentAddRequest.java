package com.debateseason_backend_v1.domain.ontology.model.request;

import java.time.LocalDate;
import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

@Schema(description = "전개 추가 — 사건 아래 후속 소식(날짜 + 한 문장 + 근거 기사)을 붙인다")
public record DevelopmentAddRequest(

	@Schema(description = "파이프라인 제안 ID. 재호출 시 처음 결과를 돌려준다", example = "dev-add-20261213-01")
	@NotBlank(message = "proposalId 는 필수입니다.")
	@Size(max = 64, message = "proposalId 는 64자 이하입니다.")
	String proposalId,

	@NotEmpty(message = "developments 는 1건 이상이어야 합니다.")
	@Size(max = 50, message = "developments 는 한 번에 50건까지입니다.")
	List<@Valid Development> developments,

	@Size(max = 255)
	String reason,

	@Size(max = 64)
	String approver
) {

	@Schema(name = "DevelopmentItem", description = "전개 1건")
	public record Development(
		@Schema(description = "전개 날짜", example = "2026-11-18")
		LocalDate date,

		@Schema(description = "한 문장", example = "교육부가 응시자 전원 재시험 방침을 밝혔다.")
		@NotBlank(message = "text 는 필수입니다.")
		@Size(max = 500, message = "text 는 500자 이하입니다.")
		String text,

		@Schema(description = "근거 기사 media.id 목록. 하나라도 없으면 404 + 무저장")
		@Size(max = 200)
		List<Long> mediaIds
	) {
	}
}
