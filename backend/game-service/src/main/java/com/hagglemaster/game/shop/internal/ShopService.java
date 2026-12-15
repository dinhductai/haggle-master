package com.hagglemaster.game.shop.internal;

import com.hagglemaster.game.content.GameContent;
import com.hagglemaster.game.content.ShopItem;
import com.hagglemaster.game.player.PlayerProfile;
import com.hagglemaster.game.player.Players;
import com.hagglemaster.game.shared.ErrorCode;
import com.hagglemaster.game.shared.GameException;
import com.hagglemaster.game.shared.Money;
import com.hagglemaster.game.shared.PlayerId;
import com.hagglemaster.game.shop.Shop;
import com.hagglemaster.game.shop.domain.Checkout;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reads the balance, checks the rules and pays in one transaction; the player's version column
 * turns a concurrent double purchase into {@code CONCURRENT_MODIFICATION}.
 */
@Service
class ShopService implements Shop {

  private final GameContent content;
  private final Players players;

  ShopService(GameContent content, Players players) {
    this.content = content;
    this.players = players;
  }

  @Override
  public List<Offer> items(Set<String> ownedSkills) {
    return content.shopItems().stream()
        .map(
            item ->
                new Offer(
                    item.id(),
                    item.kind().name(),
                    item.price(),
                    item.kind() == ShopItem.Kind.SKILL && ownedSkills.contains(item.id())))
        .toList();
  }

  @Override
  @Transactional
  public PlayerProfile buy(PlayerId playerId, String itemId) {
    ShopItem item =
        content
            .shopItem(itemId)
            .orElseThrow(
                () -> new GameException(ErrorCode.VALIDATION_ERROR, "No such shop item " + itemId));
    PlayerProfile player = players.profile(playerId);
    Checkout.check(item, player.piggyBalance(), player.skills());
    return players.purchase(
        playerId,
        new Players.Purchase(
            item.id(), Money.of(item.price()), item.kind() == ShopItem.Kind.SKILL));
  }
}
