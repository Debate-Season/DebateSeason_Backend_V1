package com.debateseason_backend_v1.domain.article.model.request;

import com.debateseason_backend_v1.domain.article.entity.ArticleStatus;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;

@Schema(description = "아티클 상태 변경. 허용: REVIEW→PUBLISHED, REVIEW→HIDDEN, PUBLISHED→HIDDEN, HIDDEN→PUBLISHED")
public record ArticleStatusChangeRequest(
	@NotNull ArticleStatus status,
	@Size(max = 255) String reason,
	@Size(max = 64) String approver,
	@Schema(description = "처음 게시할 때만 쓰는 발행 시각 (KST, ISO). 지난 날짜 기사를 제 날짜로 공개할 때 채운다. "
		+ "비우면 지금. 이미 게시된 적 있는 기사는 무시(바꾸지 않음). 미래 시각은 400", example = "2026-10-13T07:00:00")
	@PastOrPresent(message = "datePublished 는 미래일 수 없습니다.")
	LocalDateTime datePublished
) {
}
