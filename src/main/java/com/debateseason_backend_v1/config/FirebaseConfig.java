package com.debateseason_backend_v1.config;

import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;

import com.google.auth.oauth2.GoogleCredentials;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.messaging.FirebaseMessaging;

import lombok.extern.slf4j.Slf4j;

/**
 * FCM 발송 클라이언트.
 *
 * firebase.enabled=true 인 환경에서만 빈을 만든다. 빈이 없으면 NotificationServiceV1 은 발송을 건너뛴다.
 * 켜져 있는데 서비스 계정 키가 없으면 기동을 실패시킨다. 조용히 꺼진 채로 배포되는 것을 막기 위해서다.
 */
@Slf4j
@Configuration
@ConditionalOnProperty(name = "firebase.enabled", havingValue = "true")
public class FirebaseConfig {

	@Bean
	public FirebaseApp firebaseApp(@Value("${firebase.credentials-path:}") String credentialsPath) throws IOException {
		if (!StringUtils.hasText(credentialsPath)) {
			throw new IllegalStateException(
				"firebase.enabled=true 인데 firebase.credentials-path(FIREBASE_CREDENTIALS_PATH)가 비어 있습니다.");
		}
		for (FirebaseApp app : FirebaseApp.getApps()) {
			if (FirebaseApp.DEFAULT_APP_NAME.equals(app.getName())) {
				return app;
			}
		}
		try (InputStream in = new FileInputStream(credentialsPath)) {
			FirebaseOptions options = FirebaseOptions.builder()
				.setCredentials(GoogleCredentials.fromStream(in))
				.build();
			FirebaseApp app = FirebaseApp.initializeApp(options);
			log.info("FirebaseApp initialized (project={})", app.getOptions().getProjectId());
			return app;
		}
	}

	@Bean
	public FirebaseMessaging firebaseMessaging(FirebaseApp firebaseApp) {
		return FirebaseMessaging.getInstance(firebaseApp);
	}
}
