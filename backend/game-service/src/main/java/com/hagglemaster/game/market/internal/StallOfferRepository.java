package com.hagglemaster.game.market.internal;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface StallOfferRepository extends JpaRepository<StallOfferEntity, StallOfferEntity.Key> {

  List<StallOfferEntity> findByKeyDayId(UUID dayId);

  List<StallOfferEntity> findByKeyDayIdAndKeyItemId(UUID dayId, String itemId);
}
