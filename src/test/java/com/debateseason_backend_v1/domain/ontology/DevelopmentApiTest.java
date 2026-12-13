package com.debateseason_backend_v1.domain.ontology;

import static org.assertj.core.api.Assertions.*;

import java.nio.charset.StandardCharsets;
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
import com.debateseason_backend_v1.domain.ontology.entity.AdminChangeLog;
import com.debateseason_backend_v1.domain.ontology.repository.AdminChangeLogRepository;
import com.debateseason_backend_v1.domain.ontology.repository.NewsEventDevelopmentRepository;
import com.debateseason_backend_v1.security.service.ServiceApiKeyFilter;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * 사건의 전개(후속 소식) 쓰기와, 공개 타임라인·이슈 관련 미디어 응답.
 */
@ActiveProfiles("test")
@SpringBootTest
@AutoConfigureMockMvc
@DisplayName("전개·이슈 관련 미디어 API")
class DevelopmentApiTest {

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
	private NewsEventDevelopmentRepository developmentRepository;
	@Autowired
	private AdminChangeLogRepository changeLogRepository;

	private long issueId;
	private long eventId;
	private long m1;
	private long m2;
	private long m3;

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

	private long media(String title) {
		return mediaJpaRepository.save(MediaEntity.builder().title(title).url("https://news.example/" + title)
			.media("테스트일보").type("news").build()).getId();
	}

	private List<Long> linkEvents(Map<String, Object>... events) throws Exception {
		JsonNode linked = data(call(MockMvcRequestBuilders.post("/api/v1/admin/issue/{id}/events", issueId),
			Map.of("proposalId", proposal(), "events", List.of(events))));
		List<Long> ids = new ArrayList<>();
		linked.path("eventIds").forEach(id -> ids.add(id.asLong()));
		return ids;
	}

	private MvcResult addDevelopments(long event, String proposalId, Map<String, Object>... developments) throws Exception {
		return call(MockMvcRequestBuilders.post("/api/v1/admin/event/{id}/developments", event),
			Map.of("proposalId", proposalId, "developments", List.of(developments), "approver", "123456789"));
	}

	private List<Long> ids(JsonNode array) {
		List<Long> result = new ArrayList<>();
		array.forEach(n -> result.add(n.asLong()));
		return result;
	}

	private JsonNode timelineEvent(long id) throws Exception {
		JsonNode items = data(mockMvc.perform(MockMvcRequestBuilders.get("/api/v1/issue/events")
			.param("issue-id", String.valueOf(issueId))).andReturn()).path("items");
		for (JsonNode item : items) {
			if (item.path("eventId").asLong() == id) {
				return item;
			}
		}
		throw new AssertionError("타임라인에 사건 " + id + " 이 없다: " + items);
	}

	@BeforeEach
	void setUp() throws Exception {
		m1 = media("m1");
		m2 = media("m2");
		m3 = media("m3");
		issueId = data(call(MockMvcRequestBuilders.post("/api/v1/admin/issue"),
			Map.of("proposalId", proposal(), "title", "시험 AI 부정행위 사태", "majorCategory", "사회"))).path("issueId").asLong();
		eventId = linkEvents(Map.of("name", "시험장 AI 커닝 적발", "date", "2026-11-14", "mediaIds", List.of(m1))).get(0);
	}

	@Nested
	@DisplayName("전개 추가")
	class Add {

		@Test
		@DisplayName("사건 아래 전개가 날짜순으로 타임라인에 나오고, 근거 기사 수가 붙는다")
		void showsInTimeline() throws Exception {
			JsonNode res = data(addDevelopments(eventId, proposal(),
				Map.of("date", "2026-11-18", "text", "교육부가 재시험 방침을 밝혔다.", "mediaIds", List.of(m2, m3)),
				Map.of("date", "2026-11-15", "text", "응시자 3명이 입건됐다.", "mediaIds", List.of(m2))));

			assertThat(res.path("developmentIds")).hasSize(2);
			JsonNode devs = timelineEvent(eventId).path("developments");
			assertThat(devs).hasSize(2);
			assertThat(devs.get(0).path("date").asText()).isEqualTo("2026-11-15");
			assertThat(devs.get(0).path("mediaCount").asInt()).isEqualTo(1);
			assertThat(devs.get(1).path("text").asText()).isEqualTo("교육부가 재시험 방침을 밝혔다.");
			assertThat(devs.get(1).path("mediaCount").asInt()).isEqualTo(2);
		}

		@Test
		@DisplayName("전개가 없는 사건은 빈 배열 (null 아님)")
		void emptyNotNull() throws Exception {
			JsonNode devs = timelineEvent(eventId).path("developments");
			assertThat(devs.isArray()).isTrue();
			assertThat(devs).isEmpty();
		}

		@Test
		@DisplayName("같은 proposalId 재호출은 처음 결과, 새로 만들지 않는다")
		void idempotent() throws Exception {
			String proposalId = proposal();
			JsonNode first = data(addDevelopments(eventId, proposalId, Map.of("date", "2026-11-15", "text", "한 문장")));
			long before = developmentRepository.count();

			JsonNode again = data(addDevelopments(eventId, proposalId, Map.of("date", "2026-11-15", "text", "한 문장")));

			assertThat(again.path("created").asBoolean()).isFalse();
			assertThat(ids(again.path("developmentIds"))).isEqualTo(ids(first.path("developmentIds")));
			assertThat(developmentRepository.count()).isEqualTo(before);
		}

		@Test
		@DisplayName("없는 media 가 섞이면 404, 흡수된 사건이면 409, 없는 사건이면 404 — 모두 무저장")
		void rejects() throws Exception {
			long before = developmentRepository.count();
			assertThat(addDevelopments(eventId, proposal(), Map.of("text", "x", "mediaIds", List.of(m1, 987654321L)))
				.getResponse().getStatus()).isEqualTo(404);

			long drop = linkEvents(Map.of("name", "흡수될 사건")).get(0);
			data(call(MockMvcRequestBuilders.post("/api/v1/admin/issue/{id}/events/merge", issueId),
				Map.of("proposalId", proposal(), "keepEventId", eventId, "dropEventId", drop)));
			assertThat(addDevelopments(drop, proposal(), Map.of("text", "x")).getResponse().getStatus()).isEqualTo(409);
			assertThat(addDevelopments(987654321L, proposal(), Map.of("text", "x")).getResponse().getStatus()).isEqualTo(404);
			assertThat(developmentRepository.count()).isEqualTo(before);
		}

		@Test
		@DisplayName("병합하면 흡수된 사건의 전개가 남긴 사건 밑에 보인다")
		void followsMerge() throws Exception {
			long drop = linkEvents(Map.of("name", "같은 사건 다른 보도", "date", "2026-11-14")).get(0);
			data(addDevelopments(drop, proposal(), Map.of("date", "2026-11-16", "text", "흡수될 사건의 전개")));

			data(call(MockMvcRequestBuilders.post("/api/v1/admin/issue/{id}/events/merge", issueId),
				Map.of("proposalId", proposal(), "keepEventId", eventId, "dropEventId", drop)));

			JsonNode devs = timelineEvent(eventId).path("developments");
			assertThat(devs).extracting(d -> d.path("text").asText()).contains("흡수될 사건의 전개");
		}
	}

	@Nested
	@DisplayName("전개 수정·삭제")
	class UpdateDelete {

		@Test
		@DisplayName("보낸 필드만 바꾸고 이력을 남긴다. 바뀐 게 없으면 changeLogId=null")
		void update() throws Exception {
			long devId = ids(data(addDevelopments(eventId, proposal(),
				Map.of("date", "2026-11-15", "text", "처음 문장", "mediaIds", List.of(m1)))).path("developmentIds")).get(0);

			Map<String, Object> body = new HashMap<>();
			body.put("text", "고친 문장");
			body.put("addMediaIds", List.of(m2));
			body.put("removeMediaIds", List.of(m1));
			JsonNode res = data(call(MockMvcRequestBuilders.patch("/api/v1/admin/development/{id}", devId), body));

			assertThat(res.path("changed").asBoolean()).isTrue();
			AdminChangeLog log = changeLogRepository.findById(res.path("changeLogId").asLong()).orElseThrow();
			assertThat(log.getAction()).isEqualTo(AdminChangeLog.Action.DEVELOPMENT_UPDATE);
			assertThat(log.getBeforeValue()).contains("처음 문장");
			JsonNode dev = timelineEvent(eventId).path("developments").get(0);
			assertThat(dev.path("text").asText()).isEqualTo("고친 문장");
			assertThat(dev.path("date").asText()).isEqualTo("2026-11-15");

			JsonNode noop = data(call(MockMvcRequestBuilders.patch("/api/v1/admin/development/{id}", devId), Map.of("text", "고친 문장")));
			assertThat(noop.path("changed").asBoolean()).isFalse();
			assertThat(noop.path("changeLogId").isNull()).isTrue();
		}

		@Test
		@DisplayName("삭제하면 타임라인에서 빠지고, 지운 내용은 이력에 남는다. 없는 id 는 404")
		void delete() throws Exception {
			long devId = ids(data(addDevelopments(eventId, proposal(),
				Map.of("date", "2026-11-15", "text", "지울 문장", "mediaIds", List.of(m1)))).path("developmentIds")).get(0);

			JsonNode res = data(call(MockMvcRequestBuilders.delete("/api/v1/admin/development/{id}", devId),
				Map.of("reason", "잘못 붙음", "approver", "123456789")));

			assertThat(timelineEvent(eventId).path("developments")).isEmpty();
			assertThat(changeLogRepository.findById(res.path("changeLogId").asLong()).orElseThrow().getBeforeValue()).contains("지울 문장");
			assertThat(call(MockMvcRequestBuilders.delete("/api/v1/admin/development/{id}", devId), null)
				.getResponse().getStatus()).isEqualTo(404);
		}
	}

	@Nested
	@DisplayName("이슈 관련 미디어")
	class IssueMedia {

		@Test
		@DisplayName("사건 보도와 전개별 미디어를 묶고, 미디어마다 어느 사건·전개에 걸렸는지 역색인을 낸다")
		void groupsAndIndexes() throws Exception {
			long devId = ids(data(addDevelopments(eventId, proposal(),
				Map.of("date", "2026-11-15", "text", "입건", "mediaIds", List.of(m1, m2)))).path("developmentIds")).get(0);

			JsonNode res = data(mockMvc.perform(MockMvcRequestBuilders.get("/api/v1/issue/media")
				.param("issue-id", String.valueOf(issueId))).andReturn());

			JsonNode event = res.path("events").get(0);
			assertThat(event.path("eventId").asLong()).isEqualTo(eventId);
			assertThat(ids(event.path("mediaIds"))).containsExactly(m1);
			assertThat(ids(event.path("developments").get(0).path("mediaIds"))).containsExactlyInAnyOrder(m1, m2);

			Map<Long, JsonNode> byId = new HashMap<>();
			res.path("media").forEach(m -> byId.put(m.path("mediaId").asLong(), m));
			assertThat(byId).containsOnlyKeys(m1, m2);
			assertThat(ids(byId.get(m1).path("eventIds"))).containsExactly(eventId);
			assertThat(ids(byId.get(m1).path("developmentIds"))).containsExactly(devId);
			assertThat(ids(byId.get(m2).path("eventIds"))).isEmpty();
			assertThat(byId.get(m2).path("press").asText()).isEqualTo("테스트일보");
			assertThat(byId.get(m2).path("url").asText()).isEqualTo("https://news.example/m2");
		}

		@Test
		@DisplayName("공개 전(DRAFT)·보관(ARCHIVED) 이슈는 404")
		void hiddenIssues() throws Exception {
			jdbc.update("UPDATE issue SET status = 'DRAFT' WHERE issue_id = ?", issueId);
			assertThat(mockMvc.perform(MockMvcRequestBuilders.get("/api/v1/issue/media").param("issue-id", String.valueOf(issueId)))
				.andReturn().getResponse().getStatus()).isEqualTo(404);
			jdbc.update("UPDATE issue SET status = 'ARCHIVED' WHERE issue_id = ?", issueId);
			assertThat(mockMvc.perform(MockMvcRequestBuilders.get("/api/v1/issue/media").param("issue-id", String.valueOf(issueId)))
				.andReturn().getResponse().getStatus()).isEqualTo(404);
		}
	}
}
