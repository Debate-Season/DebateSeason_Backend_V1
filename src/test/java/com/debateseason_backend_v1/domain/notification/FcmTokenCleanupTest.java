package com.debateseason_backend_v1.domain.notification;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.BDDMockito.*;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.debateseason_backend_v1.domain.notification.application.service.FcmTokenServiceV1;
import com.debateseason_backend_v1.domain.notification.application.service.InvalidTokenProbe;
import com.debateseason_backend_v1.domain.notification.infrastructure.FcmTokenEntity;
import com.debateseason_backend_v1.domain.notification.infrastructure.FcmTokenJpaRepository;
import com.google.firebase.messaging.BatchResponse;
import com.google.firebase.messaging.FirebaseMessagingException;
import com.google.firebase.messaging.MessagingErrorCode;
import com.google.firebase.messaging.SendResponse;

/**
 * 토큰 수명 관리: 무효 토큰 판정, 같은 기기 토큰 중복 제거.
 */
class FcmTokenCleanupTest {

	private static SendResponse ok() {
		SendResponse response = mock(SendResponse.class);
		given(response.isSuccessful()).willReturn(true);
		return response;
	}

	private static SendResponse fail(MessagingErrorCode code) {
		FirebaseMessagingException exception = mock(FirebaseMessagingException.class);
		given(exception.getMessagingErrorCode()).willReturn(code);
		SendResponse response = mock(SendResponse.class);
		given(response.isSuccessful()).willReturn(false);
		given(response.getException()).willReturn(exception);
		return response;
	}

	private static BatchResponse batch(int successCount, SendResponse... responses) {
		BatchResponse batch = mock(BatchResponse.class);
		given(batch.getResponses()).willReturn(List.of(responses));
		given(batch.getSuccessCount()).willReturn(successCount);
		return batch;
	}

	@Test
	@DisplayName("UNREGISTERED 는 지우고, INVALID_ARGUMENT 는 다른 토큰이 성공했을 때만 지운다")
	void picksInvalidTokens() {
		List<String> tokens = List.of("ok", "gone", "bad", "busy");
		BatchResponse mixed = batch(1, ok(), fail(MessagingErrorCode.UNREGISTERED),
			fail(MessagingErrorCode.INVALID_ARGUMENT), fail(MessagingErrorCode.UNAVAILABLE));

		assertThat(InvalidTokenProbe.find(tokens, mixed)).containsExactly("gone", "bad");

		// 전부 INVALID_ARGUMENT 면 메시지 문제일 수 있으니 지우지 않는다
		BatchResponse allInvalid = batch(0, fail(MessagingErrorCode.INVALID_ARGUMENT),
			fail(MessagingErrorCode.INVALID_ARGUMENT));
		assertThat(InvalidTokenProbe.find(List.of("a", "b"), allInvalid)).isEmpty();
	}

	@Test
	@DisplayName("토큰 등록 후 같은 토큰을 가진 다른 행(이전 계정 등)을 지운다")
	void upsertRemovesDuplicates() {
		FcmTokenJpaRepository repository = mock(FcmTokenJpaRepository.class);
		given(repository.findByUserIdAndDeviceId(7L, "device")).willReturn(Optional.empty());
		given(repository.saveAndFlush(any(FcmTokenEntity.class))).willAnswer(call -> {
			FcmTokenEntity entity = call.getArgument(0);
			entity.setId(55L);
			return entity;
		});

		new FcmTokenServiceV1(repository).upsertToken(7L, "device", "android", "token-x");

		ArgumentCaptor<FcmTokenEntity> saved = ArgumentCaptor.forClass(FcmTokenEntity.class);
		verify(repository).saveAndFlush(saved.capture());
		assertThat(saved.getValue().getFcmToken()).isEqualTo("token-x");
		verify(repository).deleteOtherRowsWithToken("token-x", 55L);
	}
}
