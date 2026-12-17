package com.debateseason_backend_v1.config;

import java.util.concurrent.Executor;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import lombok.extern.slf4j.Slf4j;

/**
 * 푸시 알림 발송용 비동기 실행기.
 *
 * 채팅 저장(WebSocket 스레드)이 FCM 호출을 기다리지 않게 한다. 큐가 가득 차면 그 알림은 버리고 로그만 남긴다.
 * 채팅 자체가 느려지는 것보다 알림 하나를 놓치는 편이 낫다.
 */
@Slf4j
@Configuration
@EnableAsync
public class NotificationAsyncConfig {

	@Bean(name = "notificationExecutor")
	public Executor notificationExecutor() {
		ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
		executor.setCorePoolSize(2);
		executor.setMaxPoolSize(4);
		executor.setQueueCapacity(1000);
		executor.setThreadNamePrefix("push-");
		executor.setRejectedExecutionHandler((task, pool) ->
			log.warn("Push notification queue is full; dropping one notification task."));
		executor.setWaitForTasksToCompleteOnShutdown(true);
		executor.setAwaitTerminationSeconds(10);
		executor.initialize();
		return executor;
	}
}
