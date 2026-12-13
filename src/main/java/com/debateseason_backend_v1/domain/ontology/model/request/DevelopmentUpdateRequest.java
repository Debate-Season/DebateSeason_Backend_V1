package com.debateseason_backend_v1.domain.ontology.model.request;

import java.time.LocalDate;
import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;

@Schema(description = "전개 수정 — 보낸 필드만 바꾼다")
public record DevelopmentUpdateRequest(

	@Schema(description = "새 날짜", example = "2026-11-19")
	LocalDate date,

	@Schema(description = "새 문장")
	@Size(min = 1, max = 500, message = "text 는 1~500자입니다.")
	String text,

	@Schema(description = "덧붙일 근거 기사 media.id (이미 있으면 무시)")
	@Size(max = 200)
	List<Long> addMediaIds,

	@Schema(description = "뺄 근거 기사 media.id")
	@Size(max = 200)
	List<Long> removeMediaIds,

	@Size(max = 255)
	String reason,

	@Size(max = 64)
	String approver
) {
}
