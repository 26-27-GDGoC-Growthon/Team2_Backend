package com.growthon.gonggwasa.domain.notification.repository;

import com.growthon.gonggwasa.domain.notification.entity.NotificationEvent;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationEventRepository extends JpaRepository<NotificationEvent, Long> {
    Optional<NotificationEvent> findByEventId(String eventId);
    List<NotificationEvent> findBySessionIdOrderByOccurredAtAsc(Long sessionId);
}
