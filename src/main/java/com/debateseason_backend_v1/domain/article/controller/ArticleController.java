package com.debateseason_backend_v1.domain.article.controller;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.debateseason_backend_v1.common.response.ApiResult;
import com.debateseason_backend_v1.domain.article.model.response.ArticlePublicResponse;
import com.debateseason_backend_v1.domain.article.service.ArticlePublicService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/** 토론철 아티클·사건 타임라인 공개 조회 (익명, PUBLIC_URLS). 고객사 B2B 조회와 경로를 섞지 않는다. */
@Tag(name = "Article API", description = "토론철 아티클·이슈 사건 타임라인 (익명)")
@RequiredArgsConstructor
@RestController
public class ArticleController {

	private final ArticlePublicService articlePublicService;

	@Operation(summary = "아티클 단건", description = "게시된 토론철판 아티클만. 미게시·회수·고객사판·없는 id 는 404 NOT_FOUND_ARTICLE.")
	@GetMapping("/api/v1/article")
	public ApiResult<ArticlePublicResponse.Detail> article(@RequestParam(name = "article-id") Long articleId) {
		return ApiResult.success("아티클", articlePublicService.article(articleId));
	}

	@Operation(summary = "아티클 목록", description = "게시된 토론철판, 처음 게시 시각 내림차순. 본문 없이 제목·요약·게시 시각·섹션·관련 이슈. "
		+ "size 기본 20·최대 100, 다음 페이지는 nextCursor.")
	@GetMapping("/api/v1/article/list")
	public ApiResult<ArticlePublicResponse.ListPage> list(
		@Parameter(description = "이전 응답의 nextCursor") @RequestParam(required = false) String cursor,
		@Parameter(description = "페이지 크기 (기본 20, 최대 100)") @RequestParam(required = false) Integer size) {

		return ApiResult.success("아티클 목록", articlePublicService.list(cursor, size));
	}

	@Operation(summary = "이슈 사건 타임라인", description = "이슈에 연결된 사건, 발생일 내림차순(날짜 없는 사건은 뒤). 병합된 사건은 빠지고 "
		+ "그 아티클은 흡수한 사건 밑에 보입니다. 사건마다 게시 아티클 카드(최신 발행순)와 전개(날짜순). 공개 전(DRAFT)·보관(ARCHIVED) 이슈는 404.")
	@GetMapping("/api/v1/issue/events")
	public ApiResult<ArticlePublicResponse.Timeline> timeline(
		@RequestParam(name = "issue-id") Long issueId,
		@Parameter(description = "이전 응답의 nextCursor") @RequestParam(required = false) String cursor,
		@Parameter(description = "페이지 크기 (기본 20, 최대 100)") @RequestParam(required = false) Integer size) {

		return ApiResult.success("이슈 사건 타임라인", articlePublicService.timeline(issueId, cursor, size));
	}

	@Operation(summary = "이슈 관련 미디어", description = "사건별 사건 보도 + 전개별 미디어 전체, 미디어별 역색인(eventIds·developmentIds). "
		+ "사건 순서는 타임라인과 같습니다. 표시 개수는 프론트가 정합니다. 공개 전(DRAFT)·보관(ARCHIVED) 이슈는 404.")
	@GetMapping("/api/v1/issue/media")
	public ApiResult<ArticlePublicResponse.IssueMedia> issueMedia(@RequestParam(name = "issue-id") Long issueId) {

		return ApiResult.success("이슈 관련 미디어", articlePublicService.issueMedia(issueId));
	}

	@Operation(summary = "최근 사건", description = "목록에 나오는 이슈에 걸린 사건, 토론철 등록 시각(createdAt) 내림차순. "
		+ "병합으로 흡수된 사건은 빠집니다. 사건마다 대표 아티클(게시된 최신 1건, 없으면 null). size 기본 5·최대 20.")
	@GetMapping("/api/v1/event/recent")
	public ApiResult<List<ArticlePublicResponse.RecentEvent>> recentEvents(
		@Parameter(description = "개수 (기본 5, 최대 20)") @RequestParam(required = false) Integer size) {

		return ApiResult.success("최근 사건", articlePublicService.recentEvents(size));
	}
}
