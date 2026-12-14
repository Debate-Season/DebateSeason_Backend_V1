package com.debateseason_backend_v1.domain.ontology;

import static org.assertj.core.api.Assertions.*;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import com.debateseason_backend_v1.domain.chatroom.domain.ChatRoomStatus;
import com.debateseason_backend_v1.domain.chatroom.domain.ChatRoomType;
import com.debateseason_backend_v1.domain.issue.infrastructure.entity.IssueEntity;
import com.debateseason_backend_v1.domain.issue.infrastructure.repository.IssueJpaRepository;
import com.debateseason_backend_v1.domain.issue.model.IssueStatus;
import com.debateseason_backend_v1.domain.ontology.entity.AdminChangeLog;
import com.debateseason_backend_v1.domain.ontology.repository.AdminChangeLogRepository;
import com.debateseason_backend_v1.domain.ontology.repository.ChatRoomRelationRepository;
import com.debateseason_backend_v1.domain.repository.ChatRoomRepository;
import com.debateseason_backend_v1.domain.repository.entity.ChatRoom;
import com.debateseason_backend_v1.security.service.ServiceApiKeyFilter;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

@ActiveProfiles("test")
@SpringBootTest
@AutoConfigureMockMvc
@DisplayName("토론 주제 관계 (연관 토론) API")
class RoomRelationApiTest {

	private static final String SERVICE_KEY = "test-service-key-0123456789abcdef0123456789";

	@Autowired
	private MockMvc mockMvc;
	@Autowired
	private ObjectMapper objectMapper;
	@Autowired
	private IssueJpaRepository issueRepository;
	@Autowired
	private ChatRoomRepository chatRoomRepository;
	@Autowired
	private ChatRoomRelationRepository relationRepository;
	@Autowired
	private AdminChangeLogRepository changeLogRepository;

	private IssueEntity issue;
	private long a;
	private long b;
	private long c;

	private static String proposal() {
		return "p-" + UUID.randomUUID();
	}

	private long room(IssueEntity in, String title, ChatRoomStatus status, ChatRoomType type) {
		return chatRoomRepository.save(ChatRoom.builder().issueEntity(in).title(title).status(status).roomType(type).build()).getId();
	}

	private IssueEntity issue(String title, IssueStatus status) {
		return issueRepository.save(IssueEntity.builder().title(title).majorCategory("사회").status(status).build());
	}

	private MvcResult call(MockHttpServletRequestBuilder request, Object body) throws Exception {
		MockHttpServletRequestBuilder r = request.header(ServiceApiKeyFilter.HEADER, SERVICE_KEY);
		if (body != null) {
			r = r.contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body));
		}
		return mockMvc.perform(r).andReturn();
	}

	private MvcResult add(long from, String proposalId, Map<String, Object>... relations) throws Exception {
		return call(MockMvcRequestBuilders.post("/api/v1/admin/room/{id}/relations", from),
			Map.of("proposalId", proposalId, "relations", List.of(relations), "approver", "123456789"));
	}

	private JsonNode data(MvcResult result) throws Exception {
		String body = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
		assertThat(result.getResponse().getStatus()).as(body).isEqualTo(200);
		return objectMapper.readTree(body).path("data");
	}

	private JsonNode related(long roomId) throws Exception {
		return data(mockMvc.perform(MockMvcRequestBuilders.get("/api/v1/room/related")
			.param("chatroom-id", String.valueOf(roomId))).andReturn());
	}

	private List<Long> roomIds(JsonNode array) {
		List<Long> ids = new ArrayList<>();
		array.forEach(n -> ids.add(n.path("roomId").asLong()));
		return ids;
	}

	@BeforeEach
	void setUp() {
		issue = issue("수능 AI 부정행위", IssueStatus.PUBLISHED);
		a = room(issue, "A 수능 출제 방식 개편", ChatRoomStatus.OPEN, ChatRoomType.THREAD);
		b = room(issue, "B 정답 맞히기식 시험 개편", ChatRoomStatus.OPEN, ChatRoomType.THREAD);
		c = room(issue, "C 응시 제한 10년", ChatRoomStatus.CLOSED, ChatRoomType.THREAD);
	}

	@Test
	@DisplayName("RELATED 는 대칭 — (작은 id, 큰 id) 로 1행만 저장되고 양쪽 방에서 보인다. 비로그인 조회 가능")
	void relatedSymmetric() throws Exception {
		data(add(b, proposal(), Map.of("toRoomId", a, "type", "RELATED", "reason", "같은 개편 쟁점")));

		assertThat(relationRepository.findAll()).anySatisfy(r -> {
			assertThat(r.getFromRoomId()).isEqualTo(Math.min(a, b));
			assertThat(r.getToRoomId()).isEqualTo(Math.max(a, b));
		});
		JsonNode fromA = related(a);
		assertThat(roomIds(fromA)).containsExactly(b);
		assertThat(fromA.get(0).path("type").asText()).isEqualTo("RELATED");
		assertThat(fromA.get(0).path("issueTitle").asText()).isEqualTo("수능 AI 부정행위");
		assertThat(roomIds(related(b))).containsExactly(a);

		// 반대 방향으로 다시 보내도 같은 관계라 새로 만들지 않는다
		JsonNode again = data(add(a, proposal(), Map.of("toRoomId", b, "type", "RELATED")));
		assertThat(again.path("relationIds")).isEmpty();
		assertThat(again.path("existingRelationIds")).hasSize(1);
	}

	@Test
	@DisplayName("NARROWER 는 방향 있음 — 좁은 쪽에서는 NARROWER, 넓은 쪽에서는 BROADER")
	void narrowerDirection() throws Exception {
		data(add(a, proposal(), Map.of("toRoomId", b, "type", "NARROWER")));

		assertThat(related(a).get(0).path("type").asText()).isEqualTo("NARROWER");
		assertThat(related(b).get(0).path("type").asText()).isEqualTo("BROADER");
	}

	@Test
	@DisplayName("DUPLICATE_OF 는 기록만 하고 공개하지 않는다")
	void duplicateHidden() throws Exception {
		data(add(a, proposal(), Map.of("toRoomId", b, "type", "DUPLICATE_OF")));

		assertThat(related(a)).isEmpty();
		assertThat(related(b)).isEmpty();
	}

	@Test
	@DisplayName("PREPARING·HIDDEN 방, DRAFT 이슈의 방은 빠지고 OPEN 이 CLOSED 보다 먼저 온다")
	void publicFilterAndOrder() throws Exception {
		long preparing = room(issue, "준비 중", ChatRoomStatus.PREPARING, ChatRoomType.THREAD);
		long hidden = room(issue, "숨김", ChatRoomStatus.HIDDEN, ChatRoomType.THREAD);
		long draftRoom = room(issue("공개 전 이슈", IssueStatus.DRAFT), "공개 전 이슈의 방", ChatRoomStatus.OPEN, ChatRoomType.THREAD);
		data(add(a, proposal(),
			Map.of("toRoomId", c, "type", "RELATED"),
			Map.of("toRoomId", b, "type", "RELATED"),
			Map.of("toRoomId", preparing, "type", "RELATED"),
			Map.of("toRoomId", hidden, "type", "RELATED"),
			Map.of("toRoomId", draftRoom, "type", "RELATED")));

		JsonNode res = related(a);
		assertThat(roomIds(res)).containsExactly(b, c);
		assertThat(res.get(1).path("status").asText()).isEqualTo("CLOSED");
	}

	@Test
	@DisplayName("같은 proposalId 재호출은 처음 결과를 돌려주고 다시 저장하지 않는다")
	void idempotent() throws Exception {
		String p = proposal();
		JsonNode first = data(add(a, p, Map.of("toRoomId", b, "type", "RELATED")));
		JsonNode second = data(add(a, p, Map.of("toRoomId", c, "type", "RELATED")));

		assertThat(first.path("created").asBoolean()).isTrue();
		assertThat(second.path("created").asBoolean()).isFalse();
		assertThat(second.path("relationIds")).isEqualTo(first.path("relationIds"));
		assertThat(roomIds(related(a))).containsExactly(b);
	}

	@Test
	@DisplayName("없는 방 404, 자기 자신·컨테이너 방 400 — 아무것도 저장하지 않는다")
	void rejects() throws Exception {
		long container = room(issue, "컨테이너", ChatRoomStatus.OPEN, ChatRoomType.CONTAINER);
		long before = relationRepository.count();

		assertThat(add(a, proposal(), Map.of("toRoomId", b, "type", "RELATED"), Map.of("toRoomId", 99999999L, "type", "RELATED"))
			.getResponse().getStatus()).isEqualTo(404);
		assertThat(add(a, proposal(), Map.of("toRoomId", a, "type", "RELATED")).getResponse().getStatus()).isEqualTo(400);
		assertThat(add(a, proposal(), Map.of("toRoomId", container, "type", "RELATED")).getResponse().getStatus()).isEqualTo(400);
		assertThat(relationRepository.count()).isEqualTo(before);
		assertThat(mockMvc.perform(MockMvcRequestBuilders.get("/api/v1/room/related").param("chatroom-id", "99999999"))
			.andReturn().getResponse().getStatus()).isEqualTo(404);
	}

	@Test
	@DisplayName("삭제하면 공개에서 빠지고, 지운 내용이 변경 이력 before 에 남는다")
	void delete() throws Exception {
		long relationId = data(add(a, proposal(), Map.of("toRoomId", b, "type", "RELATED"))).path("relationIds").get(0).asLong();

		JsonNode res = data(call(MockMvcRequestBuilders.delete("/api/v1/admin/room-relation/{id}", relationId),
			Map.of("reason", "잘못 연결", "approver", "123456789")));

		assertThat(related(a)).isEmpty();
		AdminChangeLog log = changeLogRepository.findById(res.path("changeLogId").asLong()).orElseThrow();
		assertThat(log.getAction()).isEqualTo(AdminChangeLog.Action.ROOM_RELATION_DELETE);
		assertThat(log.getBeforeValue()).contains("RELATED");
		assertThat(log.getDecidedBy()).isEqualTo("service:ontology");
		assertThat(call(MockMvcRequestBuilders.delete("/api/v1/admin/room-relation/{id}", relationId), null)
			.getResponse().getStatus()).isEqualTo(404);
	}

	@Test
	@DisplayName("쓰기는 키 없이 401")
	void writeNeedsAuth() throws Exception {
		assertThat(mockMvc.perform(MockMvcRequestBuilders.post("/api/v1/admin/room/{id}/relations", a)
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(Map.of("proposalId", proposal(),
					"relations", List.of(Map.of("toRoomId", b, "type", "RELATED"))))))
			.andReturn().getResponse().getStatus()).isEqualTo(401);
	}
}
