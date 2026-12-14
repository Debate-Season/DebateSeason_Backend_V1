package com.debateseason_backend_v1.common.exception;

import org.springframework.http.HttpStatus;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum ErrorCode implements CodeInterface {

	//result code 는 임의 설정 논의를 통해 변경 될 수 있음 -ksb
	SUCCESS(0, HttpStatus.OK, "SUCCESS"),
	USER_ALREADY_EXISTS(-1, HttpStatus.CONFLICT, "USER_ALREADY_EXISTS"),
	USER_SAVED_FAILED(-2, HttpStatus.INTERNAL_SERVER_ERROR, "USER_SAVED_FAILED"),
	NOT_EXIST_USER(-3, HttpStatus.NOT_FOUND, "NOT_EXIST_USER"),
	MIS_MATCH_PASSWORD(-4, HttpStatus.UNAUTHORIZED, "MIS_MATCH_PASSWORD"),
	NOT_FOUND(-5, HttpStatus.NOT_FOUND, "NOT_FOUND"),
	DUPLICATE(-7, HttpStatus.CONFLICT, "DUPLICATE"),
	METHOD_NOT_ALLOWED(-8, HttpStatus.METHOD_NOT_ALLOWED, "METHOD_NOT_ALLOWED"),
	INTERNAL_SERVER_ERROR(-9, HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_SERVER_ERROR"),

	// 1000번대 JWT 에러
	MISSING_ACCESS_TOKEN(1002, HttpStatus.UNAUTHORIZED, "Access Token이 필요합니다."),
	EXPIRED_ACCESS_TOKEN(1000, HttpStatus.UNAUTHORIZED, "Access Token이 만료되었습니다."),
	EXPIRED_REFRESH_TOKEN(1004, HttpStatus.UNAUTHORIZED, "Refresh Token이 만료되었습니다."),
	INVALID_ACCESS_TOKEN(1001, HttpStatus.UNAUTHORIZED, "유효하지 않은 Access Token입니다."),
	INVALID_REFRESH_TOKEN(1003, HttpStatus.UNAUTHORIZED, "유효하지 않은 Refresh Token입니다."),
	INVALID_SERVICE_API_KEY(1006, HttpStatus.UNAUTHORIZED, "유효하지 않은 서비스 API 키입니다."),
	SERVICE_KEY_ROUTE_NOT_ALLOWED(1007, HttpStatus.FORBIDDEN, "이 서비스 키로 부를 수 없는 경로입니다."),
	INVALID_PARTNER_API_KEY(1008, HttpStatus.UNAUTHORIZED, "유효하지 않은 고객사 API 키입니다. X-Partner-Key 헤더를 확인하세요."),
	ACCESS_DENIED(1005, HttpStatus.FORBIDDEN, "접근 권한이 없습니다."),

	// 2000번대 프로필 관련 에러
	INVALID_NICKNAME_PATTERN(2001, HttpStatus.BAD_REQUEST, "닉네임은 한글 또는 영문으로 8자 이내로 입력해주세요."),
	DUPLICATE_NICKNAME(2002, HttpStatus.CONFLICT, "중복된 닉네임입니다."),
	NOT_FOUND_PROFILE(2003, HttpStatus.NOT_FOUND, "프로필 정보를 찾을 수 없습니다."),
	NOT_FOUND_COMMUNITY(2004, HttpStatus.NOT_FOUND, "커뮤니티 정보를 찾을 수 없습니다."),
	NOT_FOUND_COMMUNITY_MEMBERSHIP(2005, HttpStatus.NOT_FOUND, "커뮤니티 가입 정보를 찾을 수 없습니다."),
	ALREADY_EXIST_PROFILE(2006, HttpStatus.CONFLICT, "이미 프로필이 등록된 사용자입니다."),
	NOT_SUPPORTED_GENDER_TYPE(2007, HttpStatus.BAD_REQUEST, "지원하지 않는 성별 타입입니다"),
	NOT_SUPPORTED_AGE_RANGE(2008, HttpStatus.BAD_REQUEST, "지원하지 않는 연령대입니다"),
	NOT_SUPPORTED_COMMUNITY(2009, HttpStatus.BAD_REQUEST, "지원하지 않는 커뮤니티입니다."),
	NOT_SUPPORTED_SOCIAL_TYPE(2010, HttpStatus.BAD_REQUEST, "지원하지 않는 소셜 타입입니다"),
	MISSING_REQUIRED_NICKNAME(2011, HttpStatus.BAD_REQUEST, "닉네임은 필수입니다."),
	MISSING_REQUIRED_COMMUNITY(2012, HttpStatus.BAD_REQUEST, "커뮤니티 선택은 필수입니다."),
	MISSING_REQUIRED_GENDER_TYPE(2013, HttpStatus.BAD_REQUEST, "성별은 선택은 필수입니다."),
	MISSING_REQUIRED_AGE_RANGE(2014, HttpStatus.BAD_REQUEST, "연령대는 선택은 필수입니다."),
	NOT_SUPPORTED_PROVINCE(2015, HttpStatus.BAD_REQUEST, "지원하지 않는 시도입니다."),
	NOT_SUPPORTED_DISTRICT(2016, HttpStatus.BAD_REQUEST, "지원하지 않는 시군구입니다."),
	INVALID_DISTRICT_PROVINCE_RELATION(2017, HttpStatus.BAD_REQUEST, "선택한 시군구가 해당 시도에 속하지 않습니다."),
	REQUIRED_NICKNAME(2018, HttpStatus.BAD_REQUEST, "닉네임은 필수입니다."),

	// 3000번대 User(인증) 관련 에러
	NOT_FOUND_USER(3000, HttpStatus.NOT_FOUND, "사용자를 찾을 수 없습니다."),
	MISSING_REQUIRED_SOCIAL_ID(3001, HttpStatus.BAD_REQUEST, "소셜 고유 ID는 필수입니다."),
	MISSING_REQUIRED_SOCIAL_TYPE(3002, HttpStatus.BAD_REQUEST, "소셜 타입은 필수입니다."),
	MISSING_REFRESH_TOKEN(3003, HttpStatus.BAD_REQUEST, "Refresh Token은 필수입니다."),
	MISSING_REQUIRED_ID_TOKEN(3004, HttpStatus.BAD_REQUEST, "ID Token은 필수입니다."),
	SOCIAL_TYPE_MISMATCH(3005, HttpStatus.BAD_REQUEST, "ID Token과 소셜 타입이 일치하지 않습니다."),
	INVALID_JWKS_URL(3006, HttpStatus.INTERNAL_SERVER_ERROR, "잘못된 JWKS URL 형식입니다."),
	ID_TOKEN_SIGNATURE_VALIDATION_FAILED(3007, HttpStatus.UNAUTHORIZED, "ID Token 서명 검증에 실패했습니다."),
	ID_TOKEN_DECODING_FAILED(3008, HttpStatus.BAD_REQUEST, "ID Token 디코딩에 실패했습니다."),
	JWKS_NETWORK_ERROR(3009, HttpStatus.SERVICE_UNAVAILABLE, "JWKS 서버와의 네트워크 연결에 실패했습니다."),
	NOT_FOUND_JWKS_KEY(3010, HttpStatus.NOT_FOUND, "요청한 JWKS 키를 찾을 수 없습니다."),
	JWKS_RATE_LIMIT_REACHED(3011, HttpStatus.TOO_MANY_REQUESTS, "JWKS 서버 요청 제한에 도달했습니다."),
	JWKS_RETRIEVAL_FAILED(3012, HttpStatus.INTERNAL_SERVER_ERROR, "JWKS 조회 중 오류가 발생했습니다."),
	PUBLIC_KEY_EXTRACTION_FAILED(3013, HttpStatus.INTERNAL_SERVER_ERROR, "공개키 추출에 실패했습니다."),
	NOT_LOGINABLE(3015, HttpStatus.UNAUTHORIZED, "로그인이 불가능한 사용자입니다."),
	NOT_WITHDRAWABLE(3016, HttpStatus.UNAUTHORIZED, "탈퇴가 불가능한 사용자입니다."),
	NOT_ANONYMIZABLE(3017, HttpStatus.UNAUTHORIZED, "암호화가 불가능한 사용자입니다."),

	//4000번대 Chat 관련 에러,
	VALUE_OUT_OF_RANGE(4003, HttpStatus.BAD_REQUEST, "메시지 값을 확인해 주세요"),
	NOT_FOUND_MESSAGE(4003, HttpStatus.BAD_REQUEST, "존재 하지 않는 메시지 입니다."),

	// 5000번대 약관 관련 에러
	NOT_FOUND_TERMS(5000, HttpStatus.NOT_FOUND, "존재하지 않는 약관입니다."),
	REQUIRED_TERMS_NOT_AGREED(5001, HttpStatus.BAD_REQUEST, "필수 약관에 모두 동의해야 합니다."),
	ALREADY_AGREED_TERMS(5002, HttpStatus.BAD_REQUEST, "이미 동의한 이용약관입니다."),

	//6000번대 신고 관련 에러
	ALREADY_REPORTED(6001, HttpStatus.CONFLICT, "이미 신고된 메시지 입니다."),
	REPORT_ALREADY_PROCESSED(6002, HttpStatus.CONFLICT, "이미 처리된 신고는 상태를 변경할 수 없습니다."),
	SELF_REPORT_NOT_ALLOWED(6003, HttpStatus.BAD_REQUEST, "자신의 메시지는 신고할 수 없습니다."),

	// 7000번대: 동시성 관련 에러
	CONCURRENT_REQUEST(7000, HttpStatus.CONFLICT, "요청 처리 중 충돌이 발생했습니다. 잠시 후 다시 시도해주세요."),

	// 8000번대: Rate Limiting 에러
	RATE_LIMIT_EXCEEDED(8000, HttpStatus.TOO_MANY_REQUESTS, "요청이 너무 많습니다. 잠시 후 다시 시도해주세요."),

	NOT_FOUND_REPORT(404, HttpStatus.NOT_FOUND, "NOT_FOUND"),

	// API 요청 에러
	BAD_REQUEST(400, HttpStatus.BAD_REQUEST, "잘못된 요청입니다."),

	// 기타
	// Issue방 관련 에러

	// 400번대
	NOT_FOUND_ISSUE(404, HttpStatus.NOT_FOUND, "주어진 id값에 해당하는 이슈방을 찾을 수 없습니다."),
	NOT_FOUND_CHATROOM(404, HttpStatus.NOT_FOUND, "주어진 chatroomId로 해당하는 채팅방을 찾을 수 없습니다."),
	NOT_FOUND_EVENT(404, HttpStatus.NOT_FOUND, "사건을 찾을 수 없습니다."),
	NOT_FOUND_DEVELOPMENT(404, HttpStatus.NOT_FOUND, "전개를 찾을 수 없습니다."),
	NOT_FOUND_ROOM_RELATION(404, HttpStatus.NOT_FOUND, "토론 주제 관계를 찾을 수 없습니다."),
	NOT_FOUND_ARTICLE(404, HttpStatus.NOT_FOUND, "아티클을 찾을 수 없습니다."),
	NOT_FOUND_NEWS(404, HttpStatus.NOT_FOUND, "뉴스를 찾을 수 없습니다."),
	ARTICLE_ALREADY_PUBLISHED(409, HttpStatus.CONFLICT, "이미 게시된 적이 있는 아티클은 다시 적재할 수 없습니다."),
	INVALID_ARTICLE_STATUS_TRANSITION(409, HttpStatus.CONFLICT, "허용되지 않는 아티클 상태 변경입니다. REVIEW→PUBLISHED·HIDDEN, PUBLISHED↔HIDDEN 만 됩니다."),
	NOT_FOUND_CHANGE_LOG(404, HttpStatus.NOT_FOUND, "변경 이력을 찾을 수 없습니다."),
	INVALID_EVENT_MERGE(409, HttpStatus.CONFLICT, "병합할 수 없는 사건입니다. 두 사건이 모두 이 이슈에 연결돼 있고 서로 달라야 하며, 이미 병합된 사건은 안 됩니다."),
	REVERT_NOT_SUPPORTED(409, HttpStatus.CONFLICT, "되돌릴 수 없는 변경입니다. 사건 수정·병합, 아티클 수정만 되돌릴 수 있습니다."),
	REVERT_CONFLICT(409, HttpStatus.CONFLICT, "그 뒤에 같은 대상이 또 바뀌어 되돌릴 수 없습니다. 최근 변경부터 되돌려 주세요."),
	INVALID_CHATROOM_STATUS_TRANSITION(409, HttpStatus.CONFLICT, "허용되지 않는 토론 주제 상태 변경입니다. 스레드의 PREPARING·OPEN·CLOSED·HIDDEN 사이만 바꿀 수 있습니다."),
	OPINION_REQUIRED_TO_CHAT(403, HttpStatus.FORBIDDEN, "채팅하려면 먼저 찬성 또는 반대를 선택해야 합니다."),
	NOT_FOUND_ISSUE_WITH_CATEGORY(400, HttpStatus.NOT_FOUND, "해당 category의 이슈방을 찾을 수 없습니다."),
	INVALID_ISSUE_STATUS_TRANSITION(409, HttpStatus.CONFLICT, "허용되지 않는 이슈 상태 변경입니다."),
	ISSUE_LAUNCH_REQUIRED(409, HttpStatus.CONFLICT, "공개 전(DRAFT) 이슈는 상태 변경이 아니라 POST /api/v1/admin/issue/{id}/launch 로 공개합니다. 버리려면 ARCHIVED."),
	EVENT_ALREADY_MERGED(409, HttpStatus.CONFLICT, "병합으로 흡수된 사건은 이슈에 연결할 수 없습니다. 흡수한 사건(merged_into)을 연결해 주세요."),
	ISSUE_NOT_LAUNCHABLE(409, HttpStatus.CONFLICT, "공개할 수 없는 이슈입니다. 이슈가 DRAFT 이고, 사건이 1건 이상 연결돼 있고, 위키 리비전이 이 이슈의 것이어야 합니다."),

	// 페이지네이션 오류
	PAGE_OUT_OF_RANGE(404, HttpStatus.NOT_FOUND, "검색범위를 넘어섰습니다. 내용을 불러올 수 없습니다."),

	// Media 관련 오류
	MEDIA_NOT_FOUND(404, HttpStatus.NOT_FOUND, "요청하신 미디어는 존재하지 않습니다."),

	// 토론위키(v1.4.0) 관련 오류
	NOT_FOUND_WIKI(404, HttpStatus.NOT_FOUND, "토론위키를 찾을 수 없습니다."),
	NOT_FOUND_WIKI_REVISION(404, HttpStatus.NOT_FOUND, "토론위키 리비전을 찾을 수 없습니다."),
	WIKI_GENERATION_UNAVAILABLE(503, HttpStatus.SERVICE_UNAVAILABLE,
		"위키 생성기가 아직 구성되지 않았습니다. (ANTHROPIC_API_KEY 대기 중)"),

	// 제거된 API
	REMOVED_API(410, HttpStatus.GONE, "지원이 종료된 API입니다. 앱을 최신 버전으로 업데이트해주세요.");

	private final Integer code;
	private final HttpStatus httpStatus;
	private final String message;

}
