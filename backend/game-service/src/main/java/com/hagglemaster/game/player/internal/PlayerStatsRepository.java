package com.hagglemaster.game.player.internal;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface PlayerStatsRepository extends JpaRepository<PlayerStatsEntity, UUID> {}
