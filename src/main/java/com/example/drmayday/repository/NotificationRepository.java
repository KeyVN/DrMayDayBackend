package com.example.drmayday.repository;

import com.example.drmayday.entity.Notification;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    Page<Notification> findByAccountIdOrderByCreatedAtDescNotificationIdDesc(Long accountId, Pageable pageable);

    boolean existsByAccountIdAndReferenceId(Long accountId, String referenceId);
}
