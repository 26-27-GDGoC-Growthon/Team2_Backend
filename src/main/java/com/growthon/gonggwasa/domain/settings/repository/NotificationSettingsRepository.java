package com.growthon.gonggwasa.domain.settings.repository;

import com.growthon.gonggwasa.domain.settings.entity.NotificationSettings;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationSettingsRepository extends JpaRepository<NotificationSettings, Long> {
    Optional<NotificationSettings> findByUserId(Long userId);
}
