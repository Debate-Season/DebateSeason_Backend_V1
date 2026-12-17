package com.debateseason_backend_v1.domain.notification.application.service;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 같은 사람에게 같은 방 알림을 window 안에 한 번만 보낸다.
 *
 * 토론이 달아오르면 메시지마다 푸시가 가서 기기가 계속 울린다. 기기에서는 collapse 키로 한 줄만 남지만
 * 소리·진동과 발송량은 그대로라서 서버에서 줄인다. window 동안의 첫 메시지만 보내고 나머지는 건너뛴다.
 * 사람 단위라서 A가 받은 직후 B가 답해도 B의 메시지는 A에게, A의 답은 B에게 각각 간다.
 *
 * 서버 한 대(Lightsail) 기준의 메모리 상태다. 재시작하면 비워지고, 그때는 한 번 더 갈 수 있다.
 */
@Component
public class ChatPushThrottle {

	private final long windowMillis;
	private final ConcurrentHashMap<String, Long> lastSentAt = new ConcurrentHashMap<>();

	public ChatPushThrottle(@Value("${notification.chat.throttle-seconds:30}") long windowSeconds) {
		this.windowMillis = Math.max(0, windowSeconds) * 1000;
	}

	/** 지금 보내도 되면 true 를 돌려주고 발송 시각을 기록한다. */
	public boolean tryAcquire(Long roomId, Long userId, long nowMillis) {
		if (windowMillis == 0) {
			return true;
		}
		AtomicBoolean acquired = new AtomicBoolean(false);
		lastSentAt.compute(roomId + ":" + userId, (key, last) -> {
			if (last == null || nowMillis - last >= windowMillis) {
				acquired.set(true);
				return nowMillis;
			}
			return last;
		});
		return acquired.get();
	}

	@Scheduled(fixedDelay = 600_000)
	public void evictExpired() {
		long now = System.currentTimeMillis();
		lastSentAt.entrySet().removeIf(entry -> now - entry.getValue() >= windowMillis);
	}

	int size() {
		return lastSentAt.size();
	}
}
