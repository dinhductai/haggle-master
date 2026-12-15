package com.hagglemaster.game.market.internal;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface DayStallRepository extends JpaRepository<DayStallEntity, DayStallEntity.Key> {

  List<DayStallEntity> findByKeyDayId(UUID dayId);
}
