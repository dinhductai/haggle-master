package com.hagglemaster.game.market.internal;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface DayRepository extends JpaRepository<DayEntity, UUID> {

  Optional<DayEntity> findByPlayerIdAndStatus(UUID playerId, DayEntity.Status status);

  int countByPlayerId(UUID playerId);
}
