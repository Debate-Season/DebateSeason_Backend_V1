package com.debateseason_backend_v1.domain.user.application.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.debateseason_backend_v1.common.exception.CustomException;
import com.debateseason_backend_v1.common.exception.ErrorCode;
import com.debateseason_backend_v1.domain.notification.application.service.FcmTokenServiceV1;
import com.debateseason_backend_v1.domain.profile.infrastructure.ProfileJpaRepository;
import com.debateseason_backend_v1.domain.repository.RefreshTokenRepository;
import com.debateseason_backend_v1.domain.repository.entity.RefreshToken;
import com.debateseason_backend_v1.domain.terms.service.TermsServiceV1;
import com.debateseason_backend_v1.domain.user.application.UserRepository;
import com.debateseason_backend_v1.domain.user.application.service.request.LogoutServiceRequest;
import com.debateseason_backend_v1.domain.user.application.service.response.LoginResponse;
import com.debateseason_backend_v1.domain.user.domain.User;
import com.debateseason_backend_v1.security.jwt.JwtUtil;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserServiceV1 {

	private final JwtUtil jwtUtil;
	private final TermsServiceV1 termsService;
	private final UserRepository userRepository;
	private final ProfileJpaRepository profileRepository;
	private final RefreshTokenRepository refreshTokenRepository;
	private final FcmTokenServiceV1 fcmTokenService;


	@Transactional
	public void logout(LogoutServiceRequest request) {

		// 서명 불일치는 isExpired() 가 잡지 않아 그대로 500 이 됐다. 재발급과 같은 헬퍼로 통일한다.
		jwtUtil.validateRefreshToken(request.refreshToken());

		if (!refreshTokenRepository.existsByCurrentToken(request.refreshToken())) {
			throw new CustomException(ErrorCode.INVALID_REFRESH_TOKEN);
		}

		refreshTokenRepository.deleteByCurrentToken(request.refreshToken());
	}

	@Transactional
	public void withdraw(Long userId) {

		User user = userRepository.findById(userId)
			.orElseThrow(() -> new CustomException(ErrorCode.NOT_FOUND_USER));

		user.withdraw();

		userRepository.save(user);
		refreshTokenRepository.deleteAllByUserId(user.getId());
		// 탈퇴한 계정의 기기로 푸시가 가지 않게 토큰도 지운다.
		fcmTokenService.deleteAllForUser(user.getId());
	}

}
