package com.hagglemaster.game.courtroom.internal;

import com.hagglemaster.game.courtroom.domain.SessionStatus;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface CourtSessionRepository extends JpaRepository<CourtSessionEntity, UUID> {

  Optional<CourtSessionEntity> findByDayIdAndStallIdAndItemId(
      UUID dayId, String stallId, String itemId);

  List<CourtSessionEntity> findByDayIdAndStatus(UUID dayId, SessionStatus status);

  List<CourtSessionEntity> findByDayId(UUID dayId);
}
