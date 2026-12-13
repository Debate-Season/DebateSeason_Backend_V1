package com.debateseason_backend_v1.domain.ontology;

import static org.assertj.core.api.Assertions.*;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import com.debateseason_backend_v1.domain.media.infrastructure.entity.MediaEntity;
import com.debateseason_backend_v1.domain.media.infrastructure.repository.MediaJpaRepository;
import com.debateseason_backend_v1.domain.ontology.repository.IssueNewsEventRepository;
import com.debateseason_backend_v1.domain.ontology.repository.NewsEventRepository;
import com.debateseason_backend_v1.security.service.ServiceApiKeyFilter;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * livence 공급용 API: 사건 공유(attach), 사건 등록 시각, 첫 게시 발행 시각, 관리 목록, DRAFT 이슈 타임라인 차단.
 * 데이터 쪽이 서비스 키로 부르는 실제 경로 그대로 돌린다.
 */
@ActiveProfiles("test")
@SpringBootTest
@AutoConfigureMockMvc
@DisplayName("livence 공급 API")
class LivenceSupplyApiTest {

	private static final String SERVICE_KEY = "test-service-key-0123456789abcdef0123456789";

	@Autowired
	private MockMvc mockMvc;
	@Autowired
	private ObjectMapper objectMapper;
	@Autowired
	private JdbcTemplate jdbc;
	@Autowired
	private MediaJpaRepository mediaJpaRepository;
	@Autowired
	private NewsEventRepository newsEventRepository;
	@Autowired
	private IssueNewsEventRepository issueNewsEventRepository;

	private long mediaId;
	private long issueA;
	private long issueB;

	private static String proposal() {
		return "p-" + UUID.randomUUID();
	}

	private MvcResult call(MockHttpServletRequestBuilder request, Object body) throws Exception {
		MockHttpServletRequestBuilder r = request.header(ServiceApiKeyFilter.HEADER, SERVICE_KEY);
		if (body != null) {
			r = r.contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body));
		}
		return mockMvc.perform(r).andReturn();
	}

	private JsonNode data(MvcResult result) throws Exception {
		String body = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
		assertThat(result.getResponse().getStatus()).as(body).isEqualTo(200);
		return objectMapper.readTree(body).path("data");
	}

	private long createIssue(String title) throws Exception {
		return data(call(MockMvcRequestBuilders.post("/api/v1/admin/issue"),
			Map.of("proposalId", proposal(), "title", title, "majorCategory", "사회"))).path("issueId").asLong();
	}

	private List<Long> linkEvents(long issueId, Map<String, Object>... events) throws Exception {
		JsonNode linked = data(call(MockMvcRequestBuilders.post("/api/v1/admin/issue/{id}/events", issueId),
			Map.of("proposalId", proposal(), "events", List.of(events))));
		List<Long> ids = new ArrayList<>();
		linked.path("eventIds").forEach(id -> ids.add(id.asLong()));
		return ids;
	}

	private MvcResult attach(long issueId, String proposalId, List<Long> eventIds) throws Exception {
		return call(MockMvcRequestBuilders.post("/api/v1/admin/issue/{id}/events/attach", issueId),
			Map.of("proposalId", proposalId, "eventIds", eventIds, "approver", "123456789"));
	}

	private List<Long> timelineEventIds(long issueId) throws Exception {
		JsonNode items = data(mockMvc.perform(MockMvcRequestBuilders.get("/api/v1/issue/events")
			.param("issue-id", String.valueOf(issueId))).andReturn()).path("items");
		List<Long> ids = new ArrayList<>();
		items.forEach(i -> ids.add(i.path("eventId").asLong()));
		return ids;
	}

	private long upsertArticle(List<Long> events) throws Exception {
		Map<String, Object> body = new HashMap<>();
		body.put("articleKey", "2026-10-13/toronchul/20261013-" + UUID.randomUUID().toString().substring(0, 8));
		body.put("edition", "toronchul");
		body.put("headline", "지난 날짜 하루 기사");
		body.put("summary", "요약이다.");
		body.put("body", List.of(Map.of("text", "첫 문단이다.", "sources", List.of(mediaId))));
		body.put("sourceMediaIds", List.of(mediaId));
		body.put("newsEventIds", events);
		return data(call(MockMvcRequestBuilders.post("/api/v1/admin/article"), body)).path("articleId").asLong();
	}

	private MvcResult publish(long articleId, Object datePublished) throws Exception {
		Map<String, Object> body = new HashMap<>();
		body.put("status", "PUBLISHED");
		body.put("approver", "desk");
		if (datePublished != null) {
			body.put("datePublished", datePublished);
		}
		return call(MockMvcRequestBuilders.patch("/api/v1/admin/article/{id}/status", articleId), body);
	}

	@BeforeEach
	void setUp() throws Exception {
		mediaId = mediaJpaRepository.save(MediaEntity.builder().title("근거 기사").type("news").build()).getId();
		issueA = createIssue("시험 AI 부정행위 사태");
		issueB = createIssue("수능 AI 부정행위 사태");
	}

	@Nested
	@DisplayName("사건 공유 (attach)")
	class Attach {

		@Test
		@DisplayName("사건을 새로 만들지 않고 다른 이슈에도 연결해, 두 이슈 타임라인에 같은 사건이 나온다")
		void sharesEventAcrossIssues() throws Exception {
			long eventId = linkEvents(issueA, Map.of("name", "시험장 AI 커닝 적발", "date", "2026-11-14")).get(0);
			long eventsBefore = newsEventRepository.count();

			JsonNode res = data(attach(issueB, proposal(), List.of(eventId)));

			assertThat(res.path("attachedEventIds").get(0).asLong()).isEqualTo(eventId);
			assertThat(res.path("created").asBoolean()).isTrue();
			assertThat(newsEventRepository.count()).isEqualTo(eventsBefore);
			assertThat(timelineEventIds(issueA)).containsExactly(eventId);
			assertThat(timelineEventIds(issueB)).containsExactly(eventId);
			JsonNode versions = data(call(MockMvcRequestBuilders.get("/api/v1/admin/issue/{id}/timeline/versions", issueB), null));
			assertThat(versions.get(0).path("snapshot").get(0).path("id").asLong()).isEqualTo(eventId);
		}

		@Test
		@DisplayName("같은 proposalId 재호출은 처음 결과, 이미 연결된 사건은 건너뛴다")
		void idempotentAndSkipsLinked() throws Exception {
			List<Long> ids = linkEvents(issueA, Map.of("name", "사건1"), Map.of("name", "사건2"));
			data(attach(issueB, proposal(), List.of(ids.get(0))));

			String proposalId = proposal();
			JsonNode first = data(attach(issueB, proposalId, ids));
			assertThat(first.path("attachedEventIds")).extracting(JsonNode::asLong).containsExactly(ids.get(1));
			assertThat(first.path("alreadyLinkedEventIds")).extracting(JsonNode::asLong).containsExactly(ids.get(0));

			JsonNode again = data(attach(issueB, proposalId, ids));
			assertThat(again.path("created").asBoolean()).isFalse();
			assertThat(again.path("attachedEventIds")).extracting(JsonNode::asLong).containsExactly(ids.get(1));
			assertThat(issueNewsEventRepository.findByIssueId(issueB)).hasSize(2);
		}

		@Test
		@DisplayName("없는 사건이 섞이면 404, 병합으로 흡수된 사건이면 409 이고 아무것도 연결하지 않는다")
		void rejectsMissingAndMerged() throws Exception {
			List<Long> ids = linkEvents(issueA, Map.of("name", "남길 사건"), Map.of("name", "흡수될 사건"));
			data(call(MockMvcRequestBuilders.post("/api/v1/admin/issue/{id}/events/merge", issueA),
				Map.of("proposalId", proposal(), "keepEventId", ids.get(0), "dropEventId", ids.get(1))));

			assertThat(attach(issueB, proposal(), List.of(ids.get(0), 987654321L)).getResponse().getStatus()).isEqualTo(404);
			assertThat(attach(issueB, proposal(), List.of(ids.get(0), ids.get(1))).getResponse().getStatus()).isEqualTo(409);
			assertThat(issueNewsEventRepository.findByIssueId(issueB)).isEmpty();
		}

		@Test
		@DisplayName("롤백은 연결 해제 — 이 이슈에서만 빠지고 원래 이슈에는 남는다")
		void unlinkRollsBackOnlyThatIssue() throws Exception {
			long eventId = linkEvents(issueA, Map.of("name", "공유 사건")).get(0);
			data(attach(issueB, proposal(), List.of(eventId)));

			data(call(MockMvcRequestBuilders.delete("/api/v1/admin/issue/{id}/events", issueB), Map.of("eventIds", List.of(eventId))));

			assertThat(timelineEventIds(issueB)).isEmpty();
			assertThat(timelineEventIds(issueA)).containsExactly(eventId);
		}
	}

	@Nested
	@DisplayName("사건 등록 시각 (createdAt)")
	class EventCreatedAt {

		@Test
		@DisplayName("보내면 그 시각으로, 안 보내면 지금으로 등록한다")
		void usesGivenCreatedAt() throws Exception {
			LocalDateTime past = LocalDateTime.of(2026, 10, 17, 22, 0);
			List<Long> ids = linkEvents(issueA,
				Map.of("name", "옛 사건", "date", "2026-10-17", "createdAt", "2026-10-17T22:00:00"),
				Map.of("name", "새 사건"));

			assertThat(newsEventRepository.findById(ids.get(0)).orElseThrow().getCreatedAt()).isEqualTo(past);
			assertThat(newsEventRepository.findById(ids.get(1)).orElseThrow().getCreatedAt())
				.isAfter(LocalDateTime.now().minusMinutes(1));
		}

		@Test
		@DisplayName("미래 시각은 400 이고 아무것도 만들지 않는다")
		void rejectsFuture() throws Exception {
			long before = newsEventRepository.count();
			MvcResult res = call(MockMvcRequestBuilders.post("/api/v1/admin/issue/{id}/events", issueA),
				Map.of("proposalId", proposal(), "events",
					List.of(Map.of("name", "미래 사건", "createdAt", LocalDateTime.now().plusDays(1).withNano(0).toString()))));

			assertThat(res.getResponse().getStatus()).isEqualTo(400);
			assertThat(newsEventRepository.count()).isEqualTo(before);
		}
	}

	@Nested
	@DisplayName("첫 게시 발행 시각 (datePublished)")
	class DatePublished {

		@Test
		@DisplayName("첫 게시 때 보낸 시각이 발행 시각이 되고, 회수 후 재게시나 다시 보낸 값으로는 바뀌지 않는다")
		void setsOnlyOnFirstPublish() throws Exception {
			long articleId = upsertArticle(List.of());

			JsonNode first = data(publish(articleId, "2026-10-13T07:00:00"));
			assertThat(first.path("datePublished").asText()).isEqualTo("2026-10-13T07:00:00");

			data(call(MockMvcRequestBuilders.patch("/api/v1/admin/article/{id}/status", articleId),
				Map.of("status", "HIDDEN", "approver", "desk")));
			JsonNode again = data(publish(articleId, "2026-11-01T07:00:00"));
			assertThat(again.path("datePublished").asText()).isEqualTo("2026-10-13T07:00:00");

			JsonNode detail = data(mockMvc.perform(MockMvcRequestBuilders.get("/api/v1/article")
				.param("article-id", String.valueOf(articleId))).andReturn());
			assertThat(detail.path("datePublished").asText()).startsWith("2026-10-13T07:00");
		}

		@Test
		@DisplayName("미래 시각은 400 이고 게시되지 않는다")
		void rejectsFuture() throws Exception {
			long articleId = upsertArticle(List.of());

			MvcResult res = publish(articleId, LocalDateTime.now().plusDays(1).withNano(0).toString());

			assertThat(res.getResponse().getStatus()).isEqualTo(400);
			assertThat(mockMvc.perform(MockMvcRequestBuilders.get("/api/v1/article")
				.param("article-id", String.valueOf(articleId))).andReturn().getResponse().getStatus()).isEqualTo(404);
		}
	}

	@Nested
	@DisplayName("관리 목록")
	class AdminList {

		@Test
		@DisplayName("REVIEW 만 적재 최신순으로, nextCursor 로 다음 페이지를 준다")
		void listsReviewWithCursor() throws Exception {
			long a1 = upsertArticle(List.of());
			long a2 = upsertArticle(List.of());
			long published = upsertArticle(List.of());
			data(publish(published, null));

			JsonNode page1 = data(call(MockMvcRequestBuilders.get("/api/v1/admin/article/list").param("size", "1"), null));
			assertThat(page1.path("items").get(0).path("articleId").asLong()).isEqualTo(a2);
			assertThat(page1.path("items").get(0).path("status").asText()).isEqualTo("REVIEW");

			JsonNode page2 = data(call(MockMvcRequestBuilders.get("/api/v1/admin/article/list")
				.param("size", "100").param("cursor", page1.path("nextCursor").asText()), null));
			List<Long> ids = new ArrayList<>();
			page2.path("items").forEach(i -> ids.add(i.path("articleId").asLong()));
			assertThat(ids).contains(a1).doesNotContain(a2, published);
		}

		@Test
		@DisplayName("인증 없이는 열리지 않는다")
		void requiresAuth() throws Exception {
			int status = mockMvc.perform(MockMvcRequestBuilders.get("/api/v1/admin/article/list")).andReturn().getResponse().getStatus();
			assertThat(status).isIn(401, 403);
		}
	}

	@Nested
	@DisplayName("공개 전(DRAFT) 이슈")
	class DraftIssue {

		@Test
		@DisplayName("DRAFT 이슈의 사건 타임라인은 id 를 알아도 404")
		void timelineHidden() throws Exception {
			linkEvents(issueA, Map.of("name", "민감한 사건 이름"));
			jdbc.update("UPDATE issue SET status = 'DRAFT' WHERE issue_id = ?", issueA);

			int status = mockMvc.perform(MockMvcRequestBuilders.get("/api/v1/issue/events")
				.param("issue-id", String.valueOf(issueA))).andReturn().getResponse().getStatus();

			assertThat(status).isEqualTo(404);
		}

		@Test
		@DisplayName("게시 기사의 관련 이슈·사건별 이슈에서 DRAFT 이슈가 빠진다")
		void articleOmitsDraftIssue() throws Exception {
			long eventId = linkEvents(issueA, Map.of("name", "공유 사건")).get(0);
			data(attach(issueB, proposal(), List.of(eventId)));
			long articleId = upsertArticle(List.of(eventId));
			data(publish(articleId, null));
			jdbc.update("UPDATE issue SET status = 'DRAFT' WHERE issue_id = ?", issueA);

			JsonNode detail = data(mockMvc.perform(MockMvcRequestBuilders.get("/api/v1/article")
				.param("article-id", String.valueOf(articleId))).andReturn());

			assertThat(detail.path("issueIds")).extracting(JsonNode::asLong).containsExactly(issueB);
			assertThat(detail.path("events").get(0).path("issueIds")).extracting(JsonNode::asLong).containsExactly(issueB);
		}
	}
}
