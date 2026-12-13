package com.debateseason_backend_v1.domain.article.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.debateseason_backend_v1.common.exception.CustomException;
import com.debateseason_backend_v1.common.exception.ErrorCode;
import com.debateseason_backend_v1.domain.article.entity.ArticleStatus;
import com.debateseason_backend_v1.domain.article.entity.ToronchulArticle;
import com.debateseason_backend_v1.domain.article.entity.ToronchulArticleEvent;
import com.debateseason_backend_v1.domain.article.entity.ToronchulArticleIssue;
import com.debateseason_backend_v1.domain.article.model.response.ArticlePublicResponse;
import com.debateseason_backend_v1.domain.article.repository.ToronchulArticleEventRepository;
import com.debateseason_backend_v1.domain.article.repository.ToronchulArticleIssueRepository;
import com.debateseason_backend_v1.domain.article.repository.ToronchulArticleRepository;
import com.debateseason_backend_v1.domain.issue.infrastructure.entity.IssueEntity;
import com.debateseason_backend_v1.domain.issue.infrastructure.repository.IssueJpaRepository;
import com.debateseason_backend_v1.domain.issue.model.IssueStatus;
import com.debateseason_backend_v1.domain.ontology.entity.IssueNewsEvent;
import com.debateseason_backend_v1.domain.media.infrastructure.entity.MediaEntity;
import com.debateseason_backend_v1.domain.media.infrastructure.repository.MediaJpaRepository;
import com.debateseason_backend_v1.domain.ontology.entity.NewsEvent;
import com.debateseason_backend_v1.domain.ontology.entity.NewsEventDevelopment;
import com.debateseason_backend_v1.domain.ontology.entity.NewsEventDevelopmentMedia;
import com.debateseason_backend_v1.domain.ontology.entity.NewsEventMedia;
import com.debateseason_backend_v1.domain.ontology.repository.IssueNewsEventRepository;
import com.debateseason_backend_v1.domain.ontology.repository.NewsEventDevelopmentMediaRepository;
import com.debateseason_backend_v1.domain.ontology.repository.NewsEventDevelopmentRepository;
import com.debateseason_backend_v1.domain.ontology.repository.NewsEventMediaRepository;
import com.debateseason_backend_v1.domain.ontology.repository.NewsEventRepository;
import com.debateseason_backend_v1.domain.ontology.service.ChangeLogWriter;
import com.fasterxml.jackson.databind.JsonNode;

import lombok.RequiredArgsConstructor;

/**
 * 토론철 아티클·사건 타임라인 공개 조회 (웹 v1.1.0, 익명).
 *
 * <p>노출 규칙: 아티클은 PUBLISHED + toronchul 판만. 이슈는 공개 전(DRAFT)·보관(ARCHIVED)을 뺀다(DORMANT 는 노출).
 * 병합된 사건(merged_into)은 따로 내지 않고 흡수한 사건으로 보인다 — 아티클 연결이 끊기지 않게.
 * 고객사(티머니) B2B 조회와 경로를 섞지 않는다(크롤러 트래픽이 미터링에 섞인다).
 */
@Service
@RequiredArgsConstructor
public class ArticlePublicService {

	static final int DEFAULT_SIZE = 20;
	static final int MAX_SIZE = 100;

	private final ToronchulArticleRepository articleRepository;
	private final ToronchulArticleEventRepository eventLinkRepository;
	private final ToronchulArticleIssueRepository issueLinkRepository;
	private final NewsEventRepository newsEventRepository;
	private final NewsEventMediaRepository newsEventMediaRepository;
	private final NewsEventDevelopmentRepository developmentRepository;
	private final NewsEventDevelopmentMediaRepository developmentMediaRepository;
	private final MediaJpaRepository mediaJpaRepository;
	private final IssueNewsEventRepository issueNewsEventRepository;
	private final IssueJpaRepository issueJpaRepository;
	private final ChangeLogWriter json;

	/**
	 * 게시된 토론철판 목록, 처음 게시 시각 내림차순 (웹 '뉴스' 메뉴). cursor = "{epochSecond}_{nano}_{id}" 불투명 문자열.
	 * 판·상태로 거르는 인덱스(edition, status, date_published)를 탄다.
	 */
	@Transactional(readOnly = true)
	public ArticlePublicResponse.ListPage list(String cursor, Integer size) {
		int limit = clamp(size);
		LocalDateTime cursorAt = null;
		long cursorId = 0;
		if (cursor != null && !cursor.isBlank()) {
			try {
				String[] p = cursor.split("_");
				cursorAt = LocalDateTime.ofEpochSecond(Long.parseLong(p[0]), Integer.parseInt(p[1]), java.time.ZoneOffset.UTC);
				cursorId = Long.parseLong(p[2]);
			} catch (RuntimeException e) {
				throw new CustomException(ErrorCode.BAD_REQUEST, "cursor 형식이 잘못됐습니다.");
			}
		}
		List<ToronchulArticle> rows = articleRepository.findPublishedPage(ToronchulArticle.TORONCHUL_EDITION, cursorAt, cursorId,
			org.springframework.data.domain.PageRequest.of(0, limit + 1));
		List<ToronchulArticle> page = rows.subList(0, Math.min(limit, rows.size()));
		String next = null;
		if (rows.size() > limit) {
			LocalDateTime t = page.get(page.size() - 1).getDatePublished();
			next = t.toEpochSecond(java.time.ZoneOffset.UTC) + "_" + t.getNano() + "_" + page.get(page.size() - 1).getId();
		}
		return new ArticlePublicResponse.ListPage(page.stream().map(a -> new ArticlePublicResponse.ListItem(a.getId(),
			a.getHeadline(), a.getSummary(), a.getDatePublished(), a.getArticleSection(), issueIdsOf(a.getId()))).toList(), next);
	}

	/** 아티클의 노출 중인 관련 이슈: 사건(병합은 흡수한 사건) 경유 + 직접 연결. */
	private List<Long> issueIdsOf(Long articleId) {
		List<Long> linked = eventLinkRepository.findByArticleId(articleId).stream().map(ToronchulArticleEvent::getNewsEventId).toList();
		Set<Long> issueIds = new LinkedHashSet<>();
		visibleIssuesByEvent(resolveMerged(linked).stream().map(NewsEvent::getId).toList()).values().forEach(issueIds::addAll);
		issueIds.addAll(visible(issueLinkRepository.findByArticleId(articleId).stream().map(ToronchulArticleIssue::getIssueId).toList()));
		return issueIds.stream().sorted().toList();
	}

	static final int RECENT_DEFAULT_SIZE = 5;
	static final int RECENT_MAX_SIZE = 20;

	/** 목록 노출 이슈에 걸린 사건, 생성 최신순 (웹 홈 '사건 발생!'). 병합으로 흡수된 사건은 빠진다. */
	@Transactional(readOnly = true)
	public List<ArticlePublicResponse.RecentEvent> recentEvents(Integer size) {
		int limit = size == null || size <= 0 ? RECENT_DEFAULT_SIZE : Math.min(size, RECENT_MAX_SIZE);
		List<Long> ids = newsEventRepository.findRecentListedIds(limit);
		if (ids.isEmpty()) {
			return List.of();
		}
		Map<Long, NewsEvent> events = newsEventRepository.findAllById(ids).stream()
			.collect(Collectors.toMap(NewsEvent::getId, Function.identity()));
		Map<Long, List<Long>> issues = new LinkedHashMap<>();
		for (Object[] row : newsEventRepository.findListedIssuePairs(ids)) {
			issues.computeIfAbsent(((Number) row[0]).longValue(), k -> new ArrayList<>()).add(((Number) row[1]).longValue());
		}
		Map<Long, List<ArticlePublicResponse.ArticleCard>> cards = articlesByEvent(ids);
		return ids.stream().map(events::get).map(e -> new ArticlePublicResponse.RecentEvent(e.getId(), e.getName(),
			e.getOccurredOn(), e.getOccurredAt(), e.getCreatedAt(), issues.getOrDefault(e.getId(), List.of()),
			cards.getOrDefault(e.getId(), List.of()).stream().findFirst().orElse(null))).toList();
	}

	@Transactional(readOnly = true)
	public ArticlePublicResponse.Detail article(Long articleId) {
		ToronchulArticle article = articleRepository.findById(articleId)
			.filter(ArticlePublicService::isPublic)
			.orElseThrow(() -> new CustomException(ErrorCode.NOT_FOUND_ARTICLE));

		// 사건: 병합된 사건은 흡수한 사건으로 바꾸고 중복을 없앤다
		List<Long> linked = eventLinkRepository.findByArticleId(articleId).stream().map(ToronchulArticleEvent::getNewsEventId).toList();
		List<NewsEvent> events = resolveMerged(linked);
		Map<Long, List<Long>> issuesByEvent = visibleIssuesByEvent(events.stream().map(NewsEvent::getId).toList());

		Set<Long> issueIds = new LinkedHashSet<>();
		issuesByEvent.values().forEach(issueIds::addAll);
		List<Long> direct = issueLinkRepository.findByArticleId(articleId).stream().map(ToronchulArticleIssue::getIssueId).toList();
		issueIds.addAll(visible(direct));

		return new ArticlePublicResponse.Detail(
			article.getId(), article.getHeadline(), article.getSummary(), paragraphs(article.getBody()),
			article.getByline(), article.isAiGenerated(), article.getArticleSection(), strings(article.getKeywords()),
			article.getDatePublished(), article.getUpdatedAt(),
			events.stream().map(e -> new ArticlePublicResponse.Event(e.getId(), e.getName(), e.getOccurredOn(), e.getOccurredAt(),
				issuesByEvent.getOrDefault(e.getId(), List.of()))).toList(),
			issueIds.stream().sorted().toList());
	}

	/**
	 * 이슈의 사건 타임라인. 사건 수가 이슈당 많지 않아(수십 건) 메모리에서 정렬·자른다.
	 * cursor = "{발생일 또는 -}:{사건 id}" — 정렬 키 그대로라 중간에 사건이 늘어도 건너뛰지 않는다.
	 */
	@Transactional(readOnly = true)
	public ArticlePublicResponse.Timeline timeline(Long issueId, String cursor, Integer size) {
		IssueEntity issue = issueJpaRepository.findById(issueId)
			.filter(ArticlePublicService::isOpenIssue)
			.orElseThrow(() -> new CustomException(ErrorCode.NOT_FOUND_ISSUE));

		List<Long> eventIds = issueNewsEventRepository.findByIssueId(issue.getId()).stream().map(IssueNewsEvent::getEventId).toList();
		List<NewsEvent> events = new ArrayList<>(newsEventRepository.findAllById(eventIds).stream()
			.filter(e -> e.getMergedInto() == null).toList());
		Comparator<NewsEvent> order = Comparator
			.comparing(NewsEvent::when, Comparator.nullsFirst(Comparator.<LocalDateTime>naturalOrder())).reversed()
			.thenComparing(NewsEvent::getId, Comparator.reverseOrder());
		events.sort(order);

		int start = 0;
		if (cursor != null && !cursor.isBlank()) {
			NewsEvent marker = parseCursor(cursor);
			while (start < events.size() && order.compare(events.get(start), marker) <= 0) {
				start++;
			}
		}
		int limit = clamp(size);
		List<NewsEvent> page = events.subList(start, Math.min(events.size(), start + limit));
		String next = start + limit < events.size() ? cursorOf(page.get(page.size() - 1)) : null;

		List<Long> pageIds = page.stream().map(NewsEvent::getId).toList();
		Map<Long, List<ArticlePublicResponse.ArticleCard>> cards = articlesByEvent(pageIds);
		Map<Long, List<NewsEventDevelopment>> developments = developmentsByEvent(owners(pageIds));
		Map<Long, Integer> mediaCounts = new LinkedHashMap<>();
		List<Long> devIds = developments.values().stream().flatMap(List::stream).map(NewsEventDevelopment::getId).toList();
		if (!devIds.isEmpty()) {
			developmentMediaRepository.findByDevelopmentIdIn(devIds).forEach(m -> mediaCounts.merge(m.getDevelopmentId(), 1, Integer::sum));
		}
		return new ArticlePublicResponse.Timeline(
			page.stream().map(e -> new ArticlePublicResponse.TimelineEvent(e.getId(), e.getName(), e.getOccurredOn(), e.getOccurredAt(),
				cards.getOrDefault(e.getId(), List.of()),
				developments.getOrDefault(e.getId(), List.of()).stream()
					.map(d -> new ArticlePublicResponse.DevelopmentCard(d.getId(), d.getOccurredOn(), d.getText(),
						mediaCounts.getOrDefault(d.getId(), 0)))
					.toList())).toList(),
			next);
	}

	// ── 내부 ────────────────────────────────────────────────────

	/**
	 * 이슈의 관련 미디어 묶음. 사건마다 사건 보도(news_event_media)와 전개별 미디어(news_event_development_media)를,
	 * 미디어마다 어느 사건·전개에 걸렸는지 역색인을 낸다. 관계는 DB 가 원본이라 위키 본문과 따로 놀지 않는다.
	 */
	@Transactional(readOnly = true)
	public ArticlePublicResponse.IssueMedia issueMedia(Long issueId) {
		IssueEntity issue = issueJpaRepository.findById(issueId)
			.filter(ArticlePublicService::isOpenIssue)
			.orElseThrow(() -> new CustomException(ErrorCode.NOT_FOUND_ISSUE));
		List<Long> linked = issueNewsEventRepository.findByIssueId(issue.getId()).stream().map(IssueNewsEvent::getEventId).toList();
		List<NewsEvent> events = new ArrayList<>(newsEventRepository.findAllById(linked).stream()
			.filter(e -> e.getMergedInto() == null).toList());
		events.sort(Comparator.comparing(NewsEvent::when, Comparator.nullsFirst(Comparator.<LocalDateTime>naturalOrder())).reversed()
			.thenComparing(NewsEvent::getId, Comparator.reverseOrder()));
		List<Long> eventIds = events.stream().map(NewsEvent::getId).toList();
		Map<Long, Long> owner = owners(eventIds);

		Map<Long, Set<Long>> eventMedia = new LinkedHashMap<>();
		if (!owner.isEmpty()) {
			for (NewsEventMedia m : newsEventMediaRepository.findByEventIdIn(owner.keySet())) {
				eventMedia.computeIfAbsent(owner.get(m.getEventId()), k -> new LinkedHashSet<>()).add(m.getMediaId());
			}
		}
		Map<Long, List<NewsEventDevelopment>> developments = developmentsByEvent(owner);
		List<Long> devIds = developments.values().stream().flatMap(List::stream).map(NewsEventDevelopment::getId).toList();
		Map<Long, List<Long>> devMedia = new LinkedHashMap<>();
		if (!devIds.isEmpty()) {
			for (NewsEventDevelopmentMedia m : developmentMediaRepository.findByDevelopmentIdIn(devIds)) {
				devMedia.computeIfAbsent(m.getDevelopmentId(), k -> new ArrayList<>()).add(m.getMediaId());
			}
		}

		Map<Long, Set<Long>> eventsByMedia = new LinkedHashMap<>();
		Map<Long, Set<Long>> devsByMedia = new LinkedHashMap<>();
		List<ArticlePublicResponse.EventMedia> eventItems = new ArrayList<>();
		for (NewsEvent e : events) {
			List<Long> mediaIds = eventMedia.getOrDefault(e.getId(), Set.of()).stream().sorted().toList();
			mediaIds.forEach(id -> eventsByMedia.computeIfAbsent(id, k -> new LinkedHashSet<>()).add(e.getId()));
			List<ArticlePublicResponse.DevelopmentMedia> devItems = new ArrayList<>();
			for (NewsEventDevelopment d : developments.getOrDefault(e.getId(), List.of())) {
				List<Long> ids = devMedia.getOrDefault(d.getId(), List.of()).stream().sorted().toList();
				ids.forEach(id -> devsByMedia.computeIfAbsent(id, k -> new LinkedHashSet<>()).add(d.getId()));
				devItems.add(new ArticlePublicResponse.DevelopmentMedia(d.getId(), d.getOccurredOn(), d.getText(), ids));
			}
			eventItems.add(new ArticlePublicResponse.EventMedia(e.getId(), e.getName(), e.getOccurredOn(), mediaIds, devItems));
		}

		Set<Long> allMedia = new LinkedHashSet<>(eventsByMedia.keySet());
		allMedia.addAll(devsByMedia.keySet());
		List<MediaEntity> media = new ArrayList<>(allMedia.isEmpty() ? List.of() : mediaJpaRepository.findAllById(allMedia));
		media.sort(Comparator.comparing(MediaEntity::getCreatedAt, Comparator.nullsLast(Comparator.<LocalDateTime>reverseOrder()))
			.thenComparing(MediaEntity::getId, Comparator.reverseOrder()));
		List<ArticlePublicResponse.MediaItem> mediaItems = media.stream().map(m -> new ArticlePublicResponse.MediaItem(
			m.getId(), m.getTitle(), m.getUrl(), m.getSrc(), m.getMedia(), m.getType(), m.getCreatedAt(),
			eventsByMedia.getOrDefault(m.getId(), Set.of()).stream().sorted().toList(),
			devsByMedia.getOrDefault(m.getId(), Set.of()).stream().sorted().toList())).toList();
		return new ArticlePublicResponse.IssueMedia(issue.getId(), eventItems, mediaItems);
	}

	/** 사건 id → 소유 사건 id. 자기 자신 + 병합으로 흡수된 사건(한 단계)은 흡수한 사건으로. */
	private Map<Long, Long> owners(List<Long> eventIds) {
		Map<Long, Long> owner = new LinkedHashMap<>();
		if (eventIds.isEmpty()) {
			return owner;
		}
		eventIds.forEach(id -> owner.put(id, id));
		newsEventRepository.findByMergedIntoIn(eventIds).forEach(e -> owner.put(e.getId(), e.getMergedInto()));
		return owner;
	}

	/** 소유 사건별 전개, 날짜 오름차순(날짜 없는 것은 뒤) → 등록 순서. 흡수된 사건의 전개도 흡수한 사건 밑으로. */
	private Map<Long, List<NewsEventDevelopment>> developmentsByEvent(Map<Long, Long> owner) {
		Map<Long, List<NewsEventDevelopment>> result = new LinkedHashMap<>();
		if (owner.isEmpty()) {
			return result;
		}
		for (NewsEventDevelopment d : developmentRepository.findByEventIdIn(owner.keySet())) {
			result.computeIfAbsent(owner.get(d.getEventId()), k -> new ArrayList<>()).add(d);
		}
		Comparator<NewsEventDevelopment> order = Comparator
			.comparing(NewsEventDevelopment::getOccurredOn, Comparator.nullsLast(Comparator.<LocalDate>naturalOrder()))
			.thenComparing(NewsEventDevelopment::getEventId)
			.thenComparingInt(NewsEventDevelopment::getSortOrder)
			.thenComparing(NewsEventDevelopment::getId);
		result.values().forEach(list -> list.sort(order));
		return result;
	}

	static boolean isPublic(ToronchulArticle a) {
		return a.getStatus() == ArticleStatus.PUBLISHED && ToronchulArticle.TORONCHUL_EDITION.equals(a.getEdition());
	}

	private Map<Long, List<ArticlePublicResponse.ArticleCard>> articlesByEvent(List<Long> eventIds) {
		if (eventIds.isEmpty()) {
			return Map.of();
		}
		// 흡수된 사건에 붙은 아티클도 흡수한 사건 밑에 보인다
		Map<Long, Long> owner = owners(eventIds);

		List<ToronchulArticleEvent> links = eventLinkRepository.findByNewsEventIdIn(owner.keySet());
		Map<Long, ToronchulArticle> articles = articleRepository.findAllById(
				links.stream().map(ToronchulArticleEvent::getArticleId).distinct().toList()).stream()
			.filter(ArticlePublicService::isPublic)
			.collect(Collectors.toMap(ToronchulArticle::getId, Function.identity()));

		Map<Long, List<ArticlePublicResponse.ArticleCard>> result = new LinkedHashMap<>();
		for (ToronchulArticleEvent link : links) {
			ToronchulArticle a = articles.get(link.getArticleId());
			if (a == null) {
				continue;
			}
			List<ArticlePublicResponse.ArticleCard> list = result.computeIfAbsent(owner.get(link.getNewsEventId()), k -> new ArrayList<>());
			if (list.stream().noneMatch(c -> c.articleId().equals(a.getId()))) {
				list.add(new ArticlePublicResponse.ArticleCard(a.getId(), a.getHeadline(), a.getSummary(), a.getDatePublished()));
			}
		}
		result.values().forEach(list -> list.sort(Comparator.comparing(ArticlePublicResponse.ArticleCard::datePublished,
			Comparator.nullsLast(Comparator.<java.time.LocalDateTime>reverseOrder()))));
		return result;
	}

	private List<NewsEvent> resolveMerged(List<Long> eventIds) {
		Map<Long, NewsEvent> byId = new LinkedHashMap<>();
		for (NewsEvent e : newsEventRepository.findAllById(eventIds)) {
			NewsEvent target = e;
			// 병합 사슬을 따라간다 (A→B→C). 순환은 병합 API 가 막지만 방어로 10단계에서 끊는다.
			for (int hop = 0; hop < 10 && target.getMergedInto() != null; hop++) {
				target = newsEventRepository.findById(target.getMergedInto()).orElse(target);
			}
			byId.putIfAbsent(target.getId(), target);
		}
		return new ArrayList<>(byId.values());
	}

	private Map<Long, List<Long>> visibleIssuesByEvent(Collection<Long> eventIds) {
		Map<Long, List<Long>> result = new LinkedHashMap<>();
		for (Long eventId : eventIds) {
			List<Long> issues = issueNewsEventRepository.findByEventId(eventId).stream().map(IssueNewsEvent::getIssueId).toList();
			result.put(eventId, visible(issues).stream().sorted().toList());
		}
		return result;
	}

	private List<Long> visible(List<Long> issueIds) {
		if (issueIds.isEmpty()) {
			return List.of();
		}
		return issueJpaRepository.findAllById(issueIds).stream()
			.filter(ArticlePublicService::isOpenIssue)
			.map(IssueEntity::getId)
			.toList();
	}

	/** 공개 응답에 낼 수 있는 이슈. 공개 전(DRAFT)은 id 를 알아도 사건 이름이 나가면 안 된다. */
	private static boolean isOpenIssue(IssueEntity issue) {
		return issue.getStatus() != IssueStatus.ARCHIVED && issue.getStatus() != IssueStatus.DRAFT;
	}

	private List<String> paragraphs(String body) {
		List<String> texts = new ArrayList<>();
		for (JsonNode p : json.read(body)) {
			String text = p.path("text").asText(null);
			if (text != null && !text.isBlank()) {
				texts.add(text);
			}
		}
		return texts;
	}

	private List<String> strings(String array) {
		List<String> values = new ArrayList<>();
		if (array != null) {
			json.read(array).forEach(v -> values.add(v.asText()));
		}
		return values;
	}

	// "{정렬 시각 또는 -}|{사건 id}". 옛 형식 "{날짜 또는 -}:{id}" 도 읽는다 (이미 나간 커서).
	private static String cursorOf(NewsEvent e) {
		return (e.when() == null ? "-" : e.when().toString()) + "|" + e.getId();
	}

	private static NewsEvent parseCursor(String cursor) {
		try {
			boolean current = cursor.contains("|");
			String[] parts = cursor.split(current ? "\\|" : ":", 2);
			NewsEvent marker = NewsEvent.builder().id(Long.parseLong(parts[1])).build();
			if (!"-".equals(parts[0])) {
				if (current) {
					marker.setOccurredAt(LocalDateTime.parse(parts[0]));
				} else {
					marker.setOccurredOn(LocalDate.parse(parts[0]));
				}
			}
			return marker;
		} catch (RuntimeException e) {
			throw new CustomException(ErrorCode.BAD_REQUEST, "cursor 형식이 잘못됐습니다.");
		}
	}

	private static int clamp(Integer size) {
		if (size == null || size <= 0) {
			return DEFAULT_SIZE;
		}
		return Math.min(size, MAX_SIZE);
	}
}
