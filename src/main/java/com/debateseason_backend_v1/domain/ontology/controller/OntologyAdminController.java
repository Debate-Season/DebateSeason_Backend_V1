package com.debateseason_backend_v1.domain.ontology.controller;

import org.springframework.security.core.Authentication;
import java.util.List;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.debateseason_backend_v1.common.response.ApiResult;
import com.debateseason_backend_v1.domain.ontology.model.request.DebateTopicCreateRequest;
import com.debateseason_backend_v1.domain.ontology.model.request.DevelopmentAddRequest;
import com.debateseason_backend_v1.domain.ontology.model.request.DevelopmentDeleteRequest;
import com.debateseason_backend_v1.domain.ontology.model.request.DevelopmentUpdateRequest;
import com.debateseason_backend_v1.domain.ontology.model.request.EventAttachRequest;
import com.debateseason_backend_v1.domain.ontology.model.request.EventLinkRequest;
import com.debateseason_backend_v1.domain.ontology.model.request.EventMergeRequest;
import com.debateseason_backend_v1.domain.ontology.model.request.EventUnlinkRequest;
import com.debateseason_backend_v1.domain.ontology.model.request.EventUpdateRequest;
import com.debateseason_backend_v1.domain.ontology.model.request.IssueCreateRequest;
import com.debateseason_backend_v1.domain.ontology.model.request.IssueLaunchRequest;
import com.debateseason_backend_v1.domain.ontology.model.request.IssueRenameRequest;
import com.debateseason_backend_v1.domain.ontology.model.request.RevertRequest;
import com.debateseason_backend_v1.domain.ontology.model.request.TopicStatusChangeRequest;
import com.debateseason_backend_v1.domain.ontology.model.response.ChangeLogResponse;
import com.debateseason_backend_v1.domain.ontology.model.response.DebateTopicCreateResponse;
import com.debateseason_backend_v1.domain.ontology.model.response.DevelopmentAddResponse;
import com.debateseason_backend_v1.domain.ontology.model.response.EventAttachResponse;
import com.debateseason_backend_v1.domain.ontology.model.response.EventLinkResponse;
import com.debateseason_backend_v1.domain.ontology.model.response.EventUnlinkResponse;
import com.debateseason_backend_v1.domain.ontology.model.response.IssueCreateResponse;
import com.debateseason_backend_v1.domain.ontology.model.response.IssueLaunchResponse;
import com.debateseason_backend_v1.domain.ontology.model.response.IssueRenameResponse;
import com.debateseason_backend_v1.domain.ontology.model.response.RevertResponse;
import com.debateseason_backend_v1.domain.ontology.model.response.TimelineVersionResponse;
import com.debateseason_backend_v1.domain.ontology.model.response.TopicStatusChangeResponse;
import com.debateseason_backend_v1.domain.ontology.service.DevelopmentService;
import com.debateseason_backend_v1.domain.ontology.service.EventTimelineService;
import com.debateseason_backend_v1.domain.ontology.service.IssueLaunchService;
import com.debateseason_backend_v1.domain.ontology.service.OntologyAdminService;
import com.debateseason_backend_v1.security.service.Actor;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/**
 * 온톨로지 제안의 승인(✅)·롤백(❌) 반영. ADMIN JWT 또는 서비스 API 키로 호출한다.
 *
 * <pre>
 * 제안          반영(✅)                                   롤백(❌)
 * 이슈 신설      POST  /admin/issue                         PATCH /admin/issue/{id}/status ARCHIVED
 * 이슈명 변경    PATCH /admin/issue/{id}                    PATCH /admin/issue/{id}  (previousTitle)
 * 잠재우기       PATCH /admin/issue/{id}/status DORMANT      PATCH /admin/issue/{id}/status PUBLISHED
 * 토론 주제      POST  /admin/issue/{id}/debate-topic        PATCH /admin/room/{id}/status HIDDEN
 * 사건 추가      POST  /admin/issue/{id}/events              DELETE /admin/issue/{id}/events
 * 사건 수정      PATCH /admin/event/{id}                     POST /admin/change-log/{id}/revert
 * 사건 병합      POST  /admin/issue/{id}/events/merge        POST /admin/change-log/{id}/revert
 * </pre>
 * 타임라인 버전은 GET /admin/issue/{id}/timeline/versions.
 */
@Tag(name = "Ontology Admin API", description = "온톨로지 승인 반영·롤백 — ADMIN 또는 서비스 키")
@RequiredArgsConstructor
@RestController
public class OntologyAdminController {

	private final OntologyAdminService ontologyAdminService;
	private final DevelopmentService developmentService;
	private final EventTimelineService eventTimelineService;
	private final IssueLaunchService issueLaunchService;

	@Operation(summary = "이슈 신설", description = "PUBLISHED 이슈와 컨테이너 방을 함께 만듭니다. 같은 proposalId 재호출은 처음 결과(created=false).")
	@PostMapping("/api/v1/admin/issue")
	public ApiResult<IssueCreateResponse> createIssue(
		@Valid @RequestBody IssueCreateRequest request, Authentication authentication) {

		return ApiResult.success("이슈를 만들었습니다.", ontologyAdminService.createIssue(request, Actor.of(authentication)));
	}

	@Operation(summary = "이슈명 변경", description = "컨테이너 방 이름도 같이 바꿉니다. 응답의 previousTitle 로 다시 부르면 롤백입니다.")
	@PatchMapping("/api/v1/admin/issue/{issueId}")
	public ApiResult<IssueRenameResponse> renameIssue(
		@PathVariable Long issueId, @Valid @RequestBody IssueRenameRequest request, Authentication authentication) {

		return ApiResult.success("이슈명을 반영했습니다.",
			ontologyAdminService.renameIssue(issueId, request, Actor.of(authentication)));
	}

	@Operation(summary = "토론 주제 신설", description = "이슈 컨테이너 아래 스레드로 만듭니다. status 는 PREPARING(미노출) 또는 OPEN, 비우면 OPEN. "
		+ "컨테이너가 없으면 함께 만듭니다.")
	@PostMapping("/api/v1/admin/issue/{issueId}/debate-topic")
	public ApiResult<DebateTopicCreateResponse> createDebateTopic(
		@PathVariable Long issueId, @Valid @RequestBody DebateTopicCreateRequest request, Authentication authentication) {

		return ApiResult.success("토론 주제를 만들었습니다.",
			ontologyAdminService.createDebateTopic(issueId, request, Actor.of(authentication)));
	}

	@Operation(summary = "토론 주제 상태 변경", description = "스레드의 PREPARING(준비)·OPEN(진행 중)·CLOSED(완료)·HIDDEN(롤백) 사이. "
		+ "PREPARING·HIDDEN 은 목록·랭킹에서 빠집니다. 컨테이너·DELETED 는 409.")
	@PatchMapping("/api/v1/admin/room/{chatRoomId}/status")
	public ApiResult<TopicStatusChangeResponse> changeTopicStatus(
		@PathVariable Long chatRoomId, @Valid @RequestBody TopicStatusChangeRequest request, Authentication authentication) {

		return ApiResult.success("토론 주제 상태를 반영했습니다.",
			ontologyAdminService.changeTopicStatus(chatRoomId, request, Actor.of(authentication)));
	}

	@Operation(summary = "사건 추가", description = "사건을 만들고 이슈에 연결합니다. mediaIds 가 하나라도 없으면 404 이고 아무것도 저장하지 않습니다.")
	@PostMapping("/api/v1/admin/issue/{issueId}/events")
	public ApiResult<EventLinkResponse> linkEvents(
		@PathVariable Long issueId, @Valid @RequestBody EventLinkRequest request, Authentication authentication) {

		return ApiResult.success("사건을 연결했습니다.",
			ontologyAdminService.linkEvents(issueId, request, Actor.of(authentication)));
	}

	@Operation(summary = "사건 공유 (기존 사건을 이 이슈에도 연결)", description = "사건을 새로 만들지 않고 연결만 합니다. "
		+ "이미 연결된 사건은 건너뜁니다. 없는 사건은 404, 병합으로 흡수된 사건은 409 EVENT_ALREADY_MERGED 이고 아무것도 저장하지 않습니다. "
		+ "같은 proposalId 재호출은 처음 결과. 롤백은 DELETE /api/v1/admin/issue/{issueId}/events (attachedEventIds).")
	@PostMapping("/api/v1/admin/issue/{issueId}/events/attach")
	public ApiResult<EventAttachResponse> attachEvents(
		@PathVariable Long issueId, @Valid @RequestBody EventAttachRequest request, Authentication authentication) {

		return ApiResult.success("사건을 연결했습니다.",
			ontologyAdminService.attachEvents(issueId, request, Actor.of(authentication)));
	}

	@Operation(summary = "사건 연결 해제", description = "사건 추가의 롤백입니다. 연결만 끊고 사건 행은 남깁니다.")
	@DeleteMapping("/api/v1/admin/issue/{issueId}/events")
	public ApiResult<EventUnlinkResponse> unlinkEvents(
		@PathVariable Long issueId, @Valid @RequestBody EventUnlinkRequest request, Authentication authentication) {

		return ApiResult.success("사건 연결을 해제했습니다.",
			ontologyAdminService.unlinkEvents(issueId, request, Actor.of(authentication)));
	}

	@Operation(summary = "사건 수정", description = "보낸 필드만 바꾸고 addMediaIds 는 근거 기사로 덧붙입니다(중복 무시). "
		+ "바뀐 게 없으면 changeLogId=null. 같은 proposalId 재호출은 처음 changeLogId.")
	@PatchMapping("/api/v1/admin/event/{eventId}")
	public ApiResult<ChangeLogResponse> updateEvent(
		@PathVariable Long eventId, @Valid @RequestBody EventUpdateRequest request, Authentication authentication) {

		return ApiResult.success("사건을 수정했습니다.", eventTimelineService.updateEvent(eventId, request, Actor.of(authentication)));
	}

	@Operation(summary = "사건 병합 (타임라인 개정)", description = "drop 의 근거 기사를 keep 에 복사하고, drop 에 merged_into 를 남기고, "
		+ "이 이슈와 drop 의 연결을 끊습니다. 행은 지우지 않습니다.")
	@PostMapping("/api/v1/admin/issue/{issueId}/events/merge")
	public ApiResult<ChangeLogResponse> mergeEvents(
		@PathVariable Long issueId, @Valid @RequestBody EventMergeRequest request, Authentication authentication) {

		return ApiResult.success("사건을 병합했습니다.", eventTimelineService.mergeEvents(issueId, request, Actor.of(authentication)));
	}

	@Operation(summary = "전개 추가", description = "사건 아래 후속 소식(날짜 + 한 문장 + 근거 기사)을 붙입니다. 한 번에 50건. "
		+ "흡수된 사건은 409 EVENT_ALREADY_MERGED, 없는 media 는 404 이고 아무것도 저장하지 않습니다. 같은 proposalId 재호출은 처음 결과.")
	@PostMapping("/api/v1/admin/event/{eventId}/developments")
	public ApiResult<DevelopmentAddResponse> addDevelopments(
		@PathVariable Long eventId, @Valid @RequestBody DevelopmentAddRequest request, Authentication authentication) {

		return ApiResult.success("전개를 추가했습니다.", developmentService.add(eventId, request, Actor.of(authentication)));
	}

	@Operation(summary = "전개 수정", description = "보낸 필드만 바꿉니다. addMediaIds 는 덧붙이고(중복 무시) removeMediaIds 는 뺍니다. 바뀐 게 없으면 changeLogId=null.")
	@PatchMapping("/api/v1/admin/development/{developmentId}")
	public ApiResult<ChangeLogResponse> updateDevelopment(
		@PathVariable Long developmentId, @Valid @RequestBody DevelopmentUpdateRequest request, Authentication authentication) {

		return ApiResult.success("전개를 수정했습니다.", developmentService.update(developmentId, request, Actor.of(authentication)));
	}

	@Operation(summary = "전개 삭제", description = "전개와 근거 기사 연결을 지웁니다. 지운 내용은 변경 이력 before 에 남습니다.")
	@DeleteMapping("/api/v1/admin/development/{developmentId}")
	public ApiResult<ChangeLogResponse> deleteDevelopment(
		@PathVariable Long developmentId, @Valid @RequestBody(required = false) DevelopmentDeleteRequest request,
		Authentication authentication) {

		return ApiResult.success("전개를 삭제했습니다.", developmentService.delete(developmentId, request, Actor.of(authentication)));
	}

	@Operation(summary = "변경 되돌리기", description = "사건 수정·병합만 되돌립니다. 그 뒤 같은 대상이 또 바뀌었으면 409. "
		+ "같은 이력을 두 번 되돌리면 changed=false.")
	@PostMapping("/api/v1/admin/change-log/{changeLogId}/revert")
	public ApiResult<RevertResponse> revert(
		@PathVariable Long changeLogId, @Valid @RequestBody RevertRequest request, Authentication authentication) {

		return ApiResult.success("변경을 되돌렸습니다.", eventTimelineService.revert(changeLogId, request, Actor.of(authentication)));
	}

	@Operation(summary = "이슈 타임라인 버전 목록", description = "최신 버전부터. snapshot 은 그 시점의 연결 사건 [{id, name, date}].")
	@GetMapping("/api/v1/admin/issue/{issueId}/timeline/versions")
	public ApiResult<List<TimelineVersionResponse>> timelineVersions(@PathVariable Long issueId) {

		return ApiResult.success("타임라인 버전을 불러왔습니다.", eventTimelineService.versions(issueId));
	}

	@Operation(summary = "이슈 공개 (launch)", description = "공개 전(DRAFT) 이슈를 위키·사건 타임라인과 함께 공개합니다. "
		+ "위키 리비전 게시 + 이슈 PUBLISHED 를 한 트랜잭션으로. 조건(이슈 DRAFT·사건 1건 이상·이 이슈의 위키 리비전)이 안 맞으면 "
		+ "409 ISSUE_NOT_LAUNCHABLE (메시지에 모자란 것). 롤백은 PATCH /admin/issue/{id}/status DRAFT.")
	@PostMapping("/api/v1/admin/issue/{issueId}/launch")
	public ApiResult<IssueLaunchResponse> launch(
		@PathVariable Long issueId, @Valid @RequestBody IssueLaunchRequest request, Authentication authentication) {

		return ApiResult.success("이슈를 공개했습니다.", issueLaunchService.launch(issueId, request, Actor.of(authentication)));
	}
}
