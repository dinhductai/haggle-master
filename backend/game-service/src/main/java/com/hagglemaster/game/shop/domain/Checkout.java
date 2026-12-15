package com.hagglemaster.game.shop.domain;

import com.hagglemaster.game.content.ShopItem;
import com.hagglemaster.game.shared.ErrorCode;
import com.hagglemaster.game.shared.GameException;
import com.hagglemaster.game.shared.Money;
import java.util.Collection;

/**
 * Whether the piggy bank can pay for a shop item (docs/03-domain-rules.md section 8). A skill is
 * bought once; snacks as often as the money lasts.
 */
public final class Checkout {

  private Checkout() {}

  public static void check(ShopItem item, Money piggyBalance, Collection<String> ownedSkills) {
    if (item.kind() == ShopItem.Kind.SKILL && ownedSkills.contains(item.id())) {
      throw new GameException(ErrorCode.SKILL_ALREADY_OWNED, "Already owned: " + item.id());
    }
    if (Money.of(item.price()).isGreaterThan(piggyBalance)) {
      throw new GameException(
          ErrorCode.INSUFFICIENT_PIGGY,
          "Price " + item.price() + " exceeds piggy balance " + piggyBalance.vnd());
    }
  }
}
