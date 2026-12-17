package com.debateseason_backend_v1.domain.notification.application.service;

import java.util.ArrayList;
import java.util.List;

import com.google.firebase.messaging.BatchResponse;
import com.google.firebase.messaging.MessagingErrorCode;
import com.google.firebase.messaging.SendResponse;

/**
 * FCM 응답에서 지울 토큰을 고른다 (Firebase 권장: https://firebase.google.com/docs/cloud-messaging/manage-tokens).
 *
 * UNREGISTERED·SENDER_ID_MISMATCH 는 토큰 문제라 바로 지운다. INVALID_ARGUMENT 는 메시지 자체가 잘못돼도
 * 나오므로, 같은 메시지가 다른 토큰에는 성공했을 때만(= 메시지는 정상) 토큰 문제로 보고 지운다.
 * 그 밖의 오류(UNAVAILABLE, QUOTA_EXCEEDED 등)는 일시적이라 남긴다.
 */
public final class InvalidTokenProbe {

	private InvalidTokenProbe() {
	}

	public static List<String> find(List<String> batch, BatchResponse response) {
		List<String> invalid = new ArrayList<>();
		List<SendResponse> responses = response.getResponses();
		for (int i = 0; i < responses.size() && i < batch.size(); i++) {
			SendResponse sendResponse = responses.get(i);
			if (sendResponse.isSuccessful() || sendResponse.getException() == null) {
				continue;
			}
			MessagingErrorCode code = sendResponse.getException().getMessagingErrorCode();
			if (code == MessagingErrorCode.UNREGISTERED || code == MessagingErrorCode.SENDER_ID_MISMATCH) {
				invalid.add(batch.get(i));
			} else if (code == MessagingErrorCode.INVALID_ARGUMENT && response.getSuccessCount() > 0) {
				invalid.add(batch.get(i));
			}
		}
		return invalid;
	}
}
