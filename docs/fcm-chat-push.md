# 채팅 푸시(FCM) — 백엔드 동작과 앱 연동

이전 Notion 문서 'FCM 알림 API'를 대신한다. 기준: v1.4.9.

## 켜고 끄기

| 설정 | 환경변수 | 기본값 | 설명 |
| --- | --- | --- | --- |
| `firebase.enabled` | `FIREBASE_ENABLED` | `false` | `true` 일 때만 FirebaseMessaging 빈을 만들고 발송한다 |
| `firebase.credentials-path` | `FIREBASE_CREDENTIALS_PATH` | (없음) | 서비스 계정 키 JSON 경로. 켰는데 비어 있으면 기동 실패 |
| `notification.chat.throttle-seconds` | `CHAT_PUSH_THROTTLE_SECONDS` | `30` | 같은 사람·같은 방 알림 최소 간격(초). 0 = 메시지마다 |
| `notification.chat.default-preview-level` | `CHAT_PUSH_DEFAULT_PREVIEW_LEVEL` | `1` | 설정을 바꾼 적 없는 사용자의 미리보기 단계 |

DB: `docs/sql/v1.4.9-chat-push.sql` 을 배포 전에 적용한다 (prod 는 `ddl-auto: none`).

## 누가 받나

채팅이 저장되면 그 토론 주제(스레드)에서 **찬성 또는 반대에 투표한 활성 회원**이 받는다.

- 빠지는 사람: 보낸 사람 계정(모든 기기), 중립·미투표, 탈퇴(대기 포함), 전체 알림 끔, 이 방 알림 끔
- 컨테이너 '전체' 발언(스레드 없음)은 투표가 없어 아무도 받지 않는다
- 같은 사람에게 같은 방 알림은 `throttle-seconds` 안에 한 번만 간다

## 페이로드

서버가 notification 블록에 **실제 문구**를 채운다. 앱이 백그라운드거나 꺼져 있으면 OS 가 이 문구를 그대로 띄운다.

| previewLevel | 제목 | 본문 | data 의 nickname·message |
| --- | --- | --- | --- |
| 1 (기본) | 토론 주제 제목 (없으면 "토론철") | 새 채팅 메시지가 있습니다. | 없음 |
| 2 | 토론 주제 제목 | 닉네임: 메시지(100자까지) | 있음 |

data: `type`(=chat), `chatId`(스레드 id), `messageId`, `topicTitle`, `issueTitle`, `previewLevel`, `deeplink`(app://chat/{chatId}), `sentAt`, (2 단계만) `nickname`, `message`.

android: priority high, ttl 1h, collapse_key·tag `chat-{chatId}`, channel `chat`.
apns: apns-priority 10, apns-expiration 1h, apns-collapse-id·thread-id `chat-{chatId}`, category `CHAT`, mutable-content 1, `sound: default`(소리 켠 사람만).

## API

Base URL: `https://api.toronchul.app/prod`. 모두 `Authorization: Bearer {ACCESS_TOKEN}` 필요.

| 메서드 | 경로 | 비고 |
| --- | --- | --- |
| POST, PUT | `/api/v1/fcm/token` | body `{fcmToken, deviceId, deviceType}`. (userId, deviceId) 기준 덮어쓰기. 같은 토큰의 다른 행(이전 계정 등)은 지운다 |
| DELETE | `/api/v1/fcm/token?deviceId=` | 로그아웃 직전 |
| GET | `/api/v1/notifications/settings` | `{chatNotificationEnabled, soundEnabled, previewLevel}` |
| PUT | `/api/v1/notifications/settings` | body 같은 모양. `previewLevel` 은 생략 가능(그대로 둠), 1 또는 2 |
| GET | `/api/v1/notifications/chatrooms/{chatRoomId}/settings` | `{chatRoomId, notificationEnabled}`. 기본 true |
| PUT | `/api/v1/notifications/chatrooms/{chatRoomId}/settings?enabled=` | chatRoomId 는 스레드 id |

`vibrationEnabled` 는 v1.4.9 에서 응답·요청에서 뺐다 (보내도 무시한다).

## 토큰 정리

- FCM 이 `UNREGISTERED`·`SENDER_ID_MISMATCH` 로 답하면 그 토큰을 지운다
- `INVALID_ARGUMENT` 는 같은 발송에서 다른 토큰이 성공했을 때만 지운다 (메시지 문제와 구분)
- 회원 탈퇴 때 그 계정의 토큰을 모두 지운다
