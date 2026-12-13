package com.debateseason_backend_v1.domain.ontology.service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.debateseason_backend_v1.common.exception.CustomException;
import com.debateseason_backend_v1.common.exception.ErrorCode;
import com.debateseason_backend_v1.domain.ontology.entity.AdminChangeLog;
import com.debateseason_backend_v1.domain.ontology.entity.AdminChangeLog.Action;
import com.debateseason_backend_v1.domain.ontology.entity.NewsEvent;
import com.debateseason_backend_v1.domain.ontology.entity.NewsEventDevelopment;
import com.debateseason_backend_v1.domain.ontology.entity.NewsEventDevelopmentMedia;
import com.debateseason_backend_v1.domain.ontology.model.request.DevelopmentAddRequest;
import com.debateseason_backend_v1.domain.ontology.model.request.DevelopmentDeleteRequest;
import com.debateseason_backend_v1.domain.ontology.model.request.DevelopmentUpdateRequest;
import com.debateseason_backend_v1.domain.ontology.model.response.ChangeLogResponse;
import com.debateseason_backend_v1.domain.ontology.model.response.DevelopmentAddResponse;
import com.debateseason_backend_v1.domain.ontology.repository.AdminChangeLogRepository;
import com.debateseason_backend_v1.domain.ontology.repository.NewsEventDevelopmentMediaRepository;
import com.debateseason_backend_v1.domain.ontology.repository.NewsEventDevelopmentRepository;
import com.debateseason_backend_v1.domain.ontology.repository.NewsEventRepository;

import lombok.RequiredArgsConstructor;

/**
 * 사건의 전개(후속 소식) 쓰기. 데이터 쪽(livence)이 서비스 키로 부른다.
 * 모든 쓰기는 변경 이력(admin_change_log)에 남는다. 삭제는 지운 내용을 before 에 남긴다.
 */
@Service
@RequiredArgsConstructor
public class DevelopmentService {

	private static final String NEWS_EVENT = "NEWS_EVENT";
	private static final String DEVELOPMENT = "DEVELOPMENT";

	private final NewsEventRepository newsEventRepository;
	private final NewsEventDevelopmentRepository developmentRepository;
	private final NewsEventDevelopmentMediaRepository developmentMediaRepository;
	private final AdminChangeLogRepository changeLogRepository;
	private final ChangeLogWriter changeLog;
	private final EventTimelineService timeline;

	/** 사건에 전개를 붙인다. 흡수된 사건이면 409, 없는 media 가 하나라도 있으면 404 이고 아무것도 저장하지 않는다. */
	@Transactional
	public DevelopmentAddResponse add(Long eventId, DevelopmentAddRequest request, String decidedBy) {
		Optional<AdminChangeLog> done = changeLogRepository.findByProposalIdAndAction(request.proposalId(), Action.DEVELOPMENT_ADD);
		if (done.isPresent()) {
			List<Long> ids = new ArrayList<>();
			changeLog.read(done.get().getAfterValue()).path("developmentIds").forEach(id -> ids.add(id.asLong()));
			return new DevelopmentAddResponse(ids, false);
		}
		NewsEvent event = newsEventRepository.findById(eventId).orElseThrow(() -> new CustomException(ErrorCode.NOT_FOUND_EVENT));
		if (event.getMergedInto() != null) {
			throw new CustomException(ErrorCode.EVENT_ALREADY_MERGED,
				"병합으로 흡수된 사건입니다. 흡수한 사건 id: " + event.getMergedInto());
		}
		Set<Long> mediaIds = new LinkedHashSet<>();
		request.developments().stream().filter(d -> d.mediaIds() != null).forEach(d -> mediaIds.addAll(d.mediaIds()));
		timeline.requireMedia(mediaIds);

		LocalDateTime now = LocalDateTime.now();
		int order = developmentRepository.countByEventId(eventId);
		List<Long> ids = new ArrayList<>();
		for (DevelopmentAddRequest.Development item : request.developments()) {
			NewsEventDevelopment dev = developmentRepository.save(NewsEventDevelopment.builder()
				.eventId(eventId)
				.occurredOn(item.date())
				.text(item.text().trim())
				.sortOrder(order++)
				.approvedBy(request.approver())
				.createdAt(now)
				.build());
			ids.add(dev.getId());
			if (item.mediaIds() != null) {
				for (Long mediaId : new LinkedHashSet<>(item.mediaIds())) {
					developmentMediaRepository.save(NewsEventDevelopmentMedia.builder().developmentId(dev.getId()).mediaId(mediaId).build());
				}
			}
		}
		changeLog.record(Action.DEVELOPMENT_ADD, NEWS_EVENT, eventId, null, Map.of("developmentIds", ids),
			request.reason(), request.proposalId(), decidedBy, request.approver());
		return new DevelopmentAddResponse(ids, true);
	}

	/** 보낸 필드만 바꾼다. 바뀐 게 없으면 changeLogId=null. */
	@Transactional
	public ChangeLogResponse update(Long developmentId, DevelopmentUpdateRequest request, String decidedBy) {
		NewsEventDevelopment dev = find(developmentId);
		Map<String, Object> before = snapshot(dev);

		boolean changed = false;
		if (request.date() != null && !request.date().equals(dev.getOccurredOn())) {
			dev.setOccurredOn(request.date());
			changed = true;
		}
		if (request.text() != null && !request.text().isBlank() && !request.text().trim().equals(dev.getText())) {
			dev.setText(request.text().trim());
			changed = true;
		}
		if (request.addMediaIds() != null && !request.addMediaIds().isEmpty()) {
			Set<Long> add = new LinkedHashSet<>(request.addMediaIds());
			timeline.requireMedia(add);
			Set<Long> have = mediaIdsOf(developmentId);
			for (Long mediaId : add) {
				if (have.add(mediaId)) {
					developmentMediaRepository.save(NewsEventDevelopmentMedia.builder().developmentId(developmentId).mediaId(mediaId).build());
					changed = true;
				}
			}
		}
		if (request.removeMediaIds() != null && !request.removeMediaIds().isEmpty()) {
			List<NewsEventDevelopmentMedia> remove = developmentMediaRepository.findByDevelopmentId(developmentId).stream()
				.filter(m -> request.removeMediaIds().contains(m.getMediaId())).toList();
			if (!remove.isEmpty()) {
				developmentMediaRepository.deleteAll(remove);
				changed = true;
			}
		}
		if (!changed) {
			return new ChangeLogResponse(null, false);
		}
		developmentRepository.flush();
		developmentMediaRepository.flush();
		AdminChangeLog log = changeLog.record(Action.DEVELOPMENT_UPDATE, DEVELOPMENT, developmentId, before, snapshot(dev),
			request.reason(), null, decidedBy, request.approver());
		return new ChangeLogResponse(log.getId(), true);
	}

	/** 전개와 근거 기사 연결을 지운다. 지운 내용은 변경 이력 before 에 남는다. 없는 id 는 404. */
	@Transactional
	public ChangeLogResponse delete(Long developmentId, DevelopmentDeleteRequest request, String decidedBy) {
		NewsEventDevelopment dev = find(developmentId);
		Map<String, Object> before = snapshot(dev);
		developmentMediaRepository.deleteAll(developmentMediaRepository.findByDevelopmentId(developmentId));
		developmentRepository.delete(dev);
		String reason = request == null ? null : request.reason();
		String approver = request == null ? null : request.approver();
		AdminChangeLog log = changeLog.record(Action.DEVELOPMENT_DELETE, DEVELOPMENT, developmentId, before, null,
			reason, null, decidedBy, approver);
		return new ChangeLogResponse(log.getId(), true);
	}

	// ── 내부 ────────────────────────────────────────────────────

	private NewsEventDevelopment find(Long developmentId) {
		return developmentRepository.findById(developmentId)
			.orElseThrow(() -> new CustomException(ErrorCode.NOT_FOUND_DEVELOPMENT));
	}

	private Set<Long> mediaIdsOf(Long developmentId) {
		Set<Long> ids = new LinkedHashSet<>();
		developmentMediaRepository.findByDevelopmentId(developmentId).forEach(m -> ids.add(m.getMediaId()));
		return ids;
	}

	private Map<String, Object> snapshot(NewsEventDevelopment dev) {
		Map<String, Object> m = new LinkedHashMap<>();
		m.put("eventId", dev.getEventId());
		m.put("date", dev.getOccurredOn() == null ? null : dev.getOccurredOn().toString());
		m.put("text", dev.getText());
		m.put("mediaIds", mediaIdsOf(dev.getId()).stream().sorted().toList());
		return m;
	}
}
