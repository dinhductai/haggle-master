package com.hagglemaster.game.shop.web;

import com.hagglemaster.game.player.web.PlayerView;
import com.hagglemaster.game.shop.Shop;
import com.hagglemaster.game.web.CurrentPlayer;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** The piggy-bank shop (docs/04-api.md section 5). */
@RestController
class ShopController {

  private final Shop shop;

  ShopController(Shop shop) {
    this.shop = shop;
  }

  record PurchaseRequest(@NotBlank String itemId) {}

  @GetMapping("/api/shop/items")
  List<Shop.Offer> items(CurrentPlayer player) {
    return shop.items(player.skills());
  }

  @PostMapping("/api/shop/purchases")
  PlayerView buy(CurrentPlayer player, @Valid @RequestBody PurchaseRequest request) {
    return PlayerView.of(shop.buy(player.id(), request.itemId()));
  }
}
