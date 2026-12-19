package com.debateseason_backend_v1.domain.notification.infrastructure;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface FcmTokenJpaRepository extends JpaRepository<FcmTokenEntity, Long> {
    List<FcmTokenEntity> findByUserIdAndActiveTrue(Long userId);
    List<FcmTokenEntity> findByUserIdInAndActiveTrue(Collection<Long> userIds);
    Optional<FcmTokenEntity> findByUserIdAndDeviceId(Long userId, String deviceId);
    void deleteByUserIdAndDeviceId(Long userId, String deviceId);

    // 한 기기(토큰)는 한 행만 남긴다. 같은 기기에서 다른 계정으로 로그인하면 이전 계정 행을 지운다.
    @Modifying
    @Query("DELETE FROM FcmTokenEntity t WHERE t.fcmToken = :fcmToken AND t.id <> :keepId")
    int deleteOtherRowsWithToken(@Param("fcmToken") String fcmToken, @Param("keepId") Long keepId);

    @Modifying
    @Query("DELETE FROM FcmTokenEntity t WHERE t.fcmToken IN :fcmTokens")
    int deleteByFcmTokenIn(@Param("fcmTokens") Collection<String> fcmTokens);

    @Modifying
    @Query("DELETE FROM FcmTokenEntity t WHERE t.userId = :userId")
    int deleteAllByUserId(@Param("userId") Long userId);
}
