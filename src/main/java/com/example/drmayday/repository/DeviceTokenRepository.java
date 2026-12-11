package com.example.drmayday.repository;

import com.example.drmayday.entity.DeviceToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface DeviceTokenRepository extends JpaRepository<DeviceToken, Long> {

    Optional<DeviceToken> findByAccountIdAndFcmToken(Long accountId, String fcmToken);

    List<DeviceToken> findByAccountId(Long accountId);

    @Modifying
    @Query("DELETE FROM DeviceToken d WHERE d.fcmToken = :fcmToken AND d.accountId <> :accountId")
    int deleteByFcmTokenAndAccountIdNot(@Param("fcmToken") String fcmToken, @Param("accountId") Long accountId);

    @Modifying
    @Query("DELETE FROM DeviceToken d WHERE d.accountId = :accountId AND d.fcmToken = :fcmToken")
    int deleteByAccountIdAndFcmToken(@Param("accountId") Long accountId, @Param("fcmToken") String fcmToken);
}
