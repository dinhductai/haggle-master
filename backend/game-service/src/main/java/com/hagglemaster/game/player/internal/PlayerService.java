package com.hagglemaster.game.player.internal;

import com.hagglemaster.game.player.PlayerKind;
import com.hagglemaster.game.player.PlayerProfile;
import com.hagglemaster.game.player.Players;
import com.hagglemaster.game.shared.Money;
import com.hagglemaster.game.shared.PlayerId;
import com.hagglemaster.game.web.PlayerSubject;
import java.time.Clock;
import java.util.Comparator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class PlayerService implements Players {

  private final PlayerRegistration registration;
  private final GuestMerge guestMerge;
  private final PlayerRepository players;
  private final PlayerStatsRepository stats;

  private final Clock clock;

  PlayerService(
      PlayerRegistration registration,
      GuestMerge guestMerge,
      PlayerRepository players,
      PlayerStatsRepository stats,
      Clock clock) {
    this.registration = registration;
    this.guestMerge = guestMerge;
    this.players = players;
    this.stats = stats;
    this.clock = clock;
  }

  @Override
  public PlayerId register(PlayerSubject subject) {
    return PlayerId.of(registration.findOrCreate(subject));
  }

  @Override
  @Transactional
  public Money recordDay(PlayerId id, DayRecord day) {
    PlayerEntity player =
        players
            .findById(id.value())
            .orElseThrow(() -> new IllegalStateException("Unknown player " + id));
    PlayerStatsEntity stat =
        stats
            .findById(id.value())
            .orElseThrow(() -> new IllegalStateException("No stats for player " + id));
    player.deposit(day.savings().vnd());
    stat.recordDay(day.punished(), day.savings().vnd(), day.courtWins());
    players.saveAndFlush(player);
    return Money.of(player.piggyBalance());
  }

  @Override
  @Transactional
  public PlayerProfile purchase(PlayerId id, Purchase purchase) {
    PlayerEntity player =
        players
            .findById(id.value())
            .orElseThrow(() -> new IllegalStateException("Unknown player " + id));
    player.withdraw(purchase.price().vnd());
    if (purchase.skill()) {
      player.addSkill(purchase.itemId(), clock.instant());
    } else {
      stats
          .findById(id.value())
          .orElseThrow(() -> new IllegalStateException("No stats for player " + id))
          .snackBought();
    }
    players.saveAndFlush(player);
    return profile(id);
  }

  @Override
  public MergeOutcome mergeGuest(PlayerSubject guest, PlayerSubject user) {
    return guestMerge.merge(guest, user);
  }

  @Override
  @Transactional(readOnly = true)
  public PlayerProfile profile(PlayerId id) {
    PlayerEntity player =
        players
            .findById(id.value())
            .orElseThrow(() -> new IllegalStateException("Unknown player " + id));
    PlayerStatsEntity stat =
        stats
            .findById(id.value())
            .orElseThrow(() -> new IllegalStateException("No stats for player " + id));
    boolean guest = player.kind() == PlayerKind.GUEST;
    return new PlayerProfile(
        id,
        player.kind(),
        guest ? null : player.displayName(),
        guest ? PlayerProfile.guestTagOf(player.id()) : null,
        Money.of(player.piggyBalance()),
        player.skills().stream()
            .sorted(Comparator.comparing(PlayerEntity.OwnedSkill::acquiredAt))
            .map(PlayerEntity.OwnedSkill::skillId)
            .toList(),
        new PlayerProfile.Stats(
            stat.daysPlayed(), stat.courtWins(), stat.punishments(), Money.of(stat.bestSavings())));
  }
}
