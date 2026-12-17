package com.debateseason_backend_v1.domain.notification.infrastructure;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ChatRoomNotificationSettingJpaRepository extends JpaRepository<ChatRoomNotificationSettingEntity, ChatRoomNotificationSettingId> {
    Optional<ChatRoomNotificationSettingEntity> findByUserIdAndChatRoomId(Long userId, Long chatRoomId);
    List<ChatRoomNotificationSettingEntity> findByChatRoomIdAndUserIdIn(Long chatRoomId, Collection<Long> userIds);
}
