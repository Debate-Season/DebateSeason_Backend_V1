package com.debateseason_backend_v1.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import com.debateseason_backend_v1.security.component.SecurityPathMatcher;
import com.debateseason_backend_v1.security.error.JwtAccessDeniedHandler;
import com.debateseason_backend_v1.security.error.JwtAuthenticationErrorHandler;
import com.debateseason_backend_v1.security.filter.ClientInfoFilter;
import com.debateseason_backend_v1.security.filter.RateLimitFilter;
import com.debateseason_backend_v1.security.jwt.JwtAuthenticationFilter;
import com.debateseason_backend_v1.security.jwt.JwtUtil;
import com.debateseason_backend_v1.security.service.ServiceApiKeyFilter;
import com.debateseason_backend_v1.security.service.ServiceApiKeys;
import com.debateseason_backend_v1.security.service.ServicePrincipal;
import com.debateseason_backend_v1.security.service.WebServerKeys;
import com.debateseason_backend_v1.security.partner.PartnerApiKeyFilter;
import com.debateseason_backend_v1.security.partner.PartnerApiKeys;
import com.fasterxml.jackson.databind.ObjectMapper;

import lombok.RequiredArgsConstructor;

@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
public class WebSecurityConfig {

	private final JwtUtil jwtUtil;
	private final JwtAuthenticationErrorHandler errorHandler;
	private final JwtAccessDeniedHandler accessDeniedHandler;
	private final SecurityPathMatcher securityPathMatcher;
	private final ObjectMapper objectMapper;
	private final ServiceApiKeys serviceApiKeys;
	private final WebServerKeys webServerKeys;
	private final PartnerApiKeys partnerApiKeys;

	@Value("${rate-limit.anonymous-requests-per-minute:100}")
	private long anonymousRateLimit;

	@Value("${rate-limit.authenticated-requests-per-minute:300}")
	private long authenticatedRateLimit;

	@Value("${rate-limit.web-server-requests-per-minute:3000}")
	private long webServerRateLimit;

	@Value("${rate-limit.partner-requests-per-minute:6000}")
	private long partnerRateLimit;

	@Value("${rate-limit.service-requests-per-minute:600}")
	private long serviceRateLimit;

	public static final String[] PUBLIC_URLS = {
		"/swagger-ui/**",
		"/v3/api-docs/**",
		"/actuator/**",
		"/ws-stomp/**",
		"/stomp/**",
		"/topic/**",
		"/api/v1/users/login",
		"/api/v2/users/login",
		"/api/v1/auth/reissue",
		"/api/v1/app/**",
		"/api/v1/sitemap/**",
		"/api/v1/article",
		"/api/v1/article/list",
		"/api/v1/issue/events",
		"/api/v1/issue/media",
		"/api/v1/room/related",
		"/api/v1/event/recent",
		// 고객사 API 는 JWT 를 보지 않는다. 인증은 PartnerApiKeyFilter(X-Partner-Key)가 한다
		"/api/partner/**"
	};

	public static final String[] OPTIONAL_AUTH_URLS = {
		"/api/v1/issue",
		"/api/v1/issue-map",
		"/api/v1/home/recommend",
		"/api/v1/home/media",
		"/api/v1/room",
		"/api/v1/users/home",
		"/api/v2/room",
		"/api/v2/wiki"
	};

	@Bean
	public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {

		JwtAuthenticationFilter jwtFilter = new JwtAuthenticationFilter(jwtUtil, errorHandler, securityPathMatcher);
		ServiceApiKeyFilter serviceKeyFilter = new ServiceApiKeyFilter(serviceApiKeys, securityPathMatcher, errorHandler);
		RateLimitFilter rateLimitFilter = new RateLimitFilter(
			securityPathMatcher, objectMapper, anonymousRateLimit, authenticatedRateLimit,
			webServerKeys, webServerRateLimit, partnerRateLimit, serviceRateLimit
		);
		PartnerApiKeyFilter partnerKeyFilter = new PartnerApiKeyFilter(partnerApiKeys, securityPathMatcher, errorHandler);

		return http
			.csrf(AbstractHttpConfigurer::disable)
			.formLogin(AbstractHttpConfigurer::disable)
			.httpBasic(AbstractHttpConfigurer::disable)
			// 인증(로그인 했는가)은 JwtAuthenticationFilter 가, 인가(권한이 있는가)는 여기가 담당한다.
			// anyRequest() 를 한 번에 authenticated() 로 바꾸면 회귀 범위가 너무 넓어지므로
			// ADMIN 전용 경로만 먼저 잠그고 나머지는 기존대로 둔다. (PRD v1.3.4 §4.3)
			.authorizeHttpRequests(auth -> {
				// 서비스 키 경로는 /api/v1/admin/** 보다 먼저 와야 한다. 먼저 맞은 규칙이 이긴다.
				for (ServiceApiKeyFilter.Route route : ServiceApiKeyFilter.ROUTES) {
					auth.requestMatchers(route.method(), route.pattern()).hasAnyRole("ADMIN", ServicePrincipal.ROLE);
				}
				auth
					.requestMatchers("/api/v1/admin/**").hasRole("ADMIN")
					.requestMatchers(HttpMethod.POST, "/api/v1/issue").hasRole("ADMIN")
					.requestMatchers(HttpMethod.POST, "/api/v1/room").hasRole("ADMIN")
					.anyRequest().permitAll();
			})
			.exceptionHandling(handler -> handler.accessDeniedHandler(accessDeniedHandler))
			// addFilterBefore 의 앵커는 Spring Security 가 아는 필터여야 하므로
			// 커스텀 필터(JwtAuthenticationFilter)를 앵커로 쓸 수 없다.
			// 같은 앵커에 등록하면 등록 순서가 유지되므로 ClientInfoFilter -> ServiceApiKeyFilter -> JWT 순이다.
			.addFilterBefore(new ClientInfoFilter(), UsernamePasswordAuthenticationFilter.class)
			.addFilterBefore(serviceKeyFilter, UsernamePasswordAuthenticationFilter.class)
			.addFilterBefore(partnerKeyFilter, UsernamePasswordAuthenticationFilter.class)
			.addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class)
			.addFilterAfter(rateLimitFilter, JwtAuthenticationFilter.class)
			.build();
	}
}
