package com.growthon.gonggwasa.domain.episode.repository;

import com.growthon.gonggwasa.domain.episode.entity.DistractionEpisode;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DistractionEpisodeRepository extends JpaRepository<DistractionEpisode, Long> {
    List<DistractionEpisode> findBySessionIdOrderByIdAsc(Long sessionId);
    Optional<DistractionEpisode> findBySessionIdAndClientKey(Long sessionId, String clientKey);
}
