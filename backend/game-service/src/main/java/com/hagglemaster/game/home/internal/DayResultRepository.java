package com.hagglemaster.game.home.internal;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface DayResultRepository extends JpaRepository<DayResultEntity, UUID> {}
