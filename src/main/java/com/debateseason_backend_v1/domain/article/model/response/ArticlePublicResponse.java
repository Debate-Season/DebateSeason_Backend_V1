package com.debateseason_backend_v1.domain.article.model.response;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonFormat;

import io.swagger.v3.oas.annotations.media.Schema;

/** 웹 공개 조회 응답 (익명). 내부 근거(문단 sources·출처 media)는 내지 않는다 — 출처 노출은 법률 검토(D7) 뒤. */
public final class ArticlePublicResponse {

	private ArticlePublicResponse() {
	}

	@Schema(name = "ArticleDetail", description = "토론철 아티클 단건")
	public record Detail(
		@Schema(description = "아티클 ID (웹 URL 은 이 값의 소문자 base36)", example = "12") Long articleId,
		@Schema(example = "코스피, 8,000선 돌파 뒤 하루 만에 4% 급락") String headline,
		@Schema(description = "평문 2~3문장. 사건 타임라인이 그대로 인용한다") String summary,
		@Schema(description = "본문 문단 (평문)") List<String> body,
		@Schema(example = "토론철 AI 기자") String byline,
		@Schema(description = "AI 생성 여부 (항상 true)", example = "true") boolean aiGenerated,
		@Schema(example = "경제") String articleSection,
		List<String> keywords,
		@Schema(description = "처음 게시된 시각 (Asia/Seoul)")
		@JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ss", timezone = "Asia/Seoul")
		LocalDateTime datePublished,
		@Schema(description = "마지막 수정 시각 (Asia/Seoul)")
		@JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ss", timezone = "Asia/Seoul")
		LocalDateTime updatedAt,
		@Schema(description = "관련 사건 (병합된 사건은 흡수한 사건으로)") List<Event> events,
		@Schema(description = "관련 이슈 — 사건 경유와 직접 연결의 합집합, 노출 중인 이슈만") List<Long> issueIds
	) {
	}

	@Schema(name = "ArticleEvent", description = "아티클의 관련 사건")
	public record Event(
		Long eventId,
		String name,
		@Schema(description = "발생일, 모르면 null", example = "2026-10-16", nullable = true)
		@JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd") LocalDate date,
		@Schema(description = "최초 발생 시각 (Asia/Seoul), 모르면 null", example = "2026-10-16T21:30:00", nullable = true)
		@JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ss", timezone = "Asia/Seoul")
		LocalDateTime occurredAt,
		@Schema(description = "이 사건이 붙은 노출 중인 이슈") List<Long> issueIds
	) {
	}

	@Schema(name = "IssueEventTimeline", description = "이슈 사건 타임라인 페이지")
	public record Timeline(
		@Schema(description = "발생일 내림차순 (날짜 없는 사건은 뒤)") List<TimelineEvent> items,
		@Schema(description = "다음 페이지 cursor. 마지막이면 null", nullable = true) String nextCursor
	) {
	}

	@Schema(name = "IssueTimelineEvent", description = "타임라인의 사건 1개")
	public record TimelineEvent(
		Long eventId,
		String name,
		@Schema(description = "발생일, 모르면 null (날짜 없는 사건은 목록 뒤)", example = "2026-10-16", nullable = true)
		@JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd") LocalDate date,
		@Schema(description = "최초 발생 시각 (Asia/Seoul), 모르면 null. 같은 날 사건은 이 시각순", example = "2026-10-16T21:30:00", nullable = true)
		@JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ss", timezone = "Asia/Seoul")
		LocalDateTime occurredAt,
		@Schema(description = "이 사건의 게시 아티클, 최신 발행순") List<ArticleCard> articles,
		@Schema(description = "이 사건의 전개(후속 소식), 날짜 오름차순(날짜 없는 것은 뒤). 없으면 빈 배열") List<DevelopmentCard> developments
	) {
	}

	@Schema(name = "DevelopmentCard", description = "사건 아래 전개 1건")
	public record DevelopmentCard(
		Long developmentId,
		@Schema(description = "전개 날짜, 모르면 null", example = "2026-11-18", nullable = true)
		@JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd") LocalDate date,
		@Schema(description = "한 문장") String text,
		@Schema(description = "근거 기사 수. 목록은 GET /api/v1/issue/media") int mediaCount
	) {
	}

	@Schema(name = "ArticleListItem", description = "아티클 목록 항목 (본문 제외)")
	public record ListItem(
		@Schema(description = "아티클 ID", example = "12") Long articleId,
		String headline,
		@Schema(description = "평문 2~3문장") String summary,
		@Schema(description = "처음 게시된 시각 (Asia/Seoul)")
		@JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ss", timezone = "Asia/Seoul")
		LocalDateTime datePublished,
		@Schema(example = "경제") String articleSection,
		@Schema(description = "관련 이슈 — 사건 경유와 직접 연결의 합집합, 노출 중인 이슈만") List<Long> issueIds
	) {
	}

	@Schema(name = "ArticleListPage", description = "아티클 목록 페이지")
	public record ListPage(
		@Schema(description = "게시 최신순") List<ListItem> items,
		@Schema(description = "다음 페이지 cursor. 마지막이면 null", nullable = true) String nextCursor
	) {
	}

	@Schema(name = "ArticleCard", description = "아티클 카드")
	public record ArticleCard(
		Long articleId,
		String headline,
		String summary,
		@JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ss", timezone = "Asia/Seoul")
		LocalDateTime datePublished
	) {
	}

	@Schema(name = "RecentEvent", description = "최근 생성된 사건 (웹 홈 '사건 발생!')")
	public record RecentEvent(
		@Schema(description = "사건 ID", example = "312") Long eventId,
		@Schema(example = "코스피 8,000선 돌파") String name,
		@Schema(description = "발생일, 모르면 null", example = "2026-10-16", nullable = true)
		@JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd") LocalDate date,
		@Schema(description = "최초 발생 시각 (Asia/Seoul), 모르면 null", example = "2026-10-16T21:30:00", nullable = true)
		@JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ss", timezone = "Asia/Seoul")
		LocalDateTime occurredAt,
		@Schema(description = "토론철에 사건이 등록된 시각 (Asia/Seoul). 목록 정렬 기준")
		@JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ss", timezone = "Asia/Seoul")
		LocalDateTime createdAt,
		@Schema(description = "이 사건이 붙은 목록 노출 이슈 (1개 이상)") List<Long> issueIds,
		@Schema(description = "대표 아티클 — 게시된 것 중 최신 1건, 없으면 null", nullable = true) ArticleCard article
	) {
	}

	@Schema(name = "IssueMedia", description = "이슈의 관련 미디어 묶음: 사건별 사건 보도 + 전개별 미디어, 미디어별 역색인")
	public record IssueMedia(
		Long issueId,
		@Schema(description = "사건, 타임라인과 같은 순서(발생일 내림차순)") List<EventMedia> events,
		@Schema(description = "이 이슈에 걸린 미디어 전체, 수집 최신순. 표시 개수는 프론트가 정한다") List<MediaItem> media
	) {
	}

	@Schema(name = "IssueMediaEvent", description = "사건 1개의 미디어")
	public record EventMedia(
		Long eventId,
		String name,
		@JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd") LocalDate date,
		@Schema(description = "사건 보도 media id (병합으로 흡수된 사건의 보도 포함)") List<Long> mediaIds,
		@Schema(description = "전개별 미디어, 날짜 오름차순") List<DevelopmentMedia> developments
	) {
	}

	@Schema(name = "IssueMediaDevelopment", description = "전개 1건의 미디어")
	public record DevelopmentMedia(
		Long developmentId,
		@JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd") LocalDate date,
		String text,
		List<Long> mediaIds
	) {
	}

	@Schema(name = "IssueMediaItem", description = "미디어 1건 + 역색인(어느 사건·전개에 걸렸는지)")
	public record MediaItem(
		Long mediaId,
		String title,
		String url,
		@Schema(description = "썸네일 이미지 URL", nullable = true) String thumbnail,
		@Schema(description = "언론사·채널", nullable = true) String press,
		@Schema(description = "news / community / youtube", nullable = true) String type,
		@JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ss", timezone = "Asia/Seoul")
		LocalDateTime collectedAt,
		@Schema(description = "이 미디어를 사건 보도로 둔 사건 id") List<Long> eventIds,
		@Schema(description = "이 미디어를 근거로 둔 전개 id") List<Long> developmentIds
	) {
	}
}
