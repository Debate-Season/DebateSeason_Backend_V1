package com.debateseason_backend_v1.domain.notification;

import static org.assertj.core.api.Assertions.*;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.debateseason_backend_v1.domain.notification.application.service.ChatPushThrottle;

class ChatPushThrottleTest {

	@Test
	@DisplayName("같은 사람·같은 방은 window 안에 한 번만, 다른 사람이나 다른 방은 따로 센다")
	void throttlesPerRoomAndUser() {
		ChatPushThrottle throttle = new ChatPushThrottle(30);

		assertThat(throttle.tryAcquire(1L, 10L, 0)).isTrue();
		assertThat(throttle.tryAcquire(1L, 10L, 29_999)).isFalse();
		assertThat(throttle.tryAcquire(1L, 11L, 1_000)).isTrue();
		assertThat(throttle.tryAcquire(2L, 10L, 1_000)).isTrue();
		assertThat(throttle.tryAcquire(1L, 10L, 30_000)).isTrue();
	}

	@Test
	@DisplayName("window 0 이면 매번 보낸다")
	void zeroWindowDisables() {
		ChatPushThrottle throttle = new ChatPushThrottle(0);

		assertThat(throttle.tryAcquire(1L, 10L, 0)).isTrue();
		assertThat(throttle.tryAcquire(1L, 10L, 0)).isTrue();
	}
}
