package com.hagglemaster.game.shop.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.hagglemaster.game.content.ShopItem;
import com.hagglemaster.game.shared.ErrorCode;
import com.hagglemaster.game.shared.GameException;
import com.hagglemaster.game.shared.Money;
import java.util.List;
import org.junit.jupiter.api.Test;

class CheckoutTest {

  private static final ShopItem SWEET_TALK =
      new ShopItem("SWEET_TALK", 30_000, ShopItem.Kind.SKILL);
  private static final ShopItem CHIPS = new ShopItem("CHIPS", 5_000, ShopItem.Kind.SNACK);

  @Test
  void exactlyEnoughMoneyBuysTheSkill() {
    assertThatCode(() -> Checkout.check(SWEET_TALK, Money.of(30_000), List.of()))
        .doesNotThrowAnyException();
  }

  @Test
  void tooLittleMoneyIsRefused() {
    assertThatThrownBy(() -> Checkout.check(SWEET_TALK, Money.of(29_000), List.of()))
        .isInstanceOfSatisfying(
            GameException.class, e -> assertThat(e.code()).isEqualTo(ErrorCode.INSUFFICIENT_PIGGY));
  }

  @Test
  void anOwnedSkillCannotBeBoughtAgain() {
    assertThatThrownBy(() -> Checkout.check(SWEET_TALK, Money.of(100_000), List.of("SWEET_TALK")))
        .isInstanceOfSatisfying(
            GameException.class,
            e -> assertThat(e.code()).isEqualTo(ErrorCode.SKILL_ALREADY_OWNED));
  }

  @Test
  void snacksCanBeBoughtAgainAndAgain() {
    assertThatCode(() -> Checkout.check(CHIPS, Money.of(5_000), List.of("CHIPS")))
        .doesNotThrowAnyException();
  }
}
