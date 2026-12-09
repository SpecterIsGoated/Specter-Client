package com.jfant.specter.modules;

import com.jfant.specter.SpecterClientAddon;
import com.jfant.specter.core.events.entity.player.AttackEntityEvent;
import com.jfant.specter.core.events.render.Render2DEvent;
import com.jfant.specter.core.settings.BoolSetting;
import com.jfant.specter.core.settings.DoubleSetting;
import com.jfant.specter.core.settings.Setting;
import com.jfant.specter.core.settings.SettingGroup;
import com.jfant.specter.core.systems.modules.Module;
import com.jfant.specter.pvp.CombatState;
import com.jfant.specter.pvp.PvpCard;
import com.jfant.specter.pvp.Targets;
import com.jfant.specter.render.CardSpot;
import com.jfant.specter.render.CardText;
import com.jfant.specter.render.Corner;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Target card: the player you are fighting with face, name, distance, totem pops, health, armour and a damage trail
 * (the last hits you landed, fading out), plus the damage dealt and taken in this fight. Pops and the trail belong to
 * the fight (CombatState), so a new fight starts clean.
 */
public class OpponentStats extends Module {
   private static final double TARGET_RANGE = 24.0;
   private static final int WIDTH = 180;
   private final SettingGroup sgGeneral = this.settings.getDefaultGroup();
   private final SettingGroup sgPosition = this.settings.createGroup("Position");
   private final Setting<Boolean> hideWithoutTarget = this.sgGeneral
      .add(new BoolSetting.Builder().name("hide-without-target").description("Leave the card out while nobody is in range.").defaultValue(true).build());
   private final Setting<Boolean> trail = this.sgGeneral
      .add(new BoolSetting.Builder().name("damage-trail").description("Show the last hits you landed on them, and the damage dealt and taken in this fight.").defaultValue(true).build());
   private final CardSpot spot = new CardSpot(this, this.sgPosition, Corner.TopCenter, 0, 3);
   private final Setting<Double> scale = this.sgPosition
      .add(
         new DoubleSetting.Builder()
            .name("scale")
            .description("Size of the card. 1 is the game's own GUI size.")
            .defaultValue(0.65)
            .min(0.25)
            .sliderRange(0.25, 2.0)
            .build()
      );
   // text built once per change, not once per frame
   private int lastDistance = Integer.MIN_VALUE;
   private String distanceText = "";
   private int lastPops = -1;
   private String popText = "";
   private int trailVersion = Integer.MIN_VALUE;
   private String trailText = "";
   private String fightText = "";

   public OpponentStats() {
      super(SpecterClientAddon.HUD, "opponent-stats", "A card for the player you are fighting: their health, totem pops, armour, how far away they are and the damage you have been dealing.");
   }

   @Override
   public void onActivate() {
      CombatState.ensure();
   }

   @EventHandler
   private void onAttack(AttackEntityEvent event) {
      Targets.hit(event.entity);
   }

   @EventHandler
   private void onRender2D(Render2DEvent event) {
      if (PvpCard.visible()) {
         Player target = Targets.current(this.mc.player.position(), TARGET_RANGE);
         if (target != null || !this.hideWithoutTarget.get() || CardSpot.previewing()) {
            this.draw(event.graphics, target);
         }
      }
   }

   private void rebuildTrail() {
      int version = CombatState.version();
      if (version == this.trailVersion) return;
      this.trailVersion = version;
      StringBuilder text = new StringBuilder();
      for (int i = 0; i < CombatState.TRAIL; i++) {
         float amount = CombatState.trailAmount(i);
         if (amount > 0.0F) text.append(text.length() == 0 ? "-" : "  -").append(PvpCard.tenths(amount / 2.0F));
      }
      this.trailText = text.toString();
      this.fightText = "dealt " + PvpCard.tenths(CombatState.damageDealt() / 2.0F) + "  took " + PvpCard.tenths(CombatState.damageTaken() / 2.0F) + " (hearts)";
   }

   private void draw(GuiGraphicsExtractor ctx, Player target) {
      int inner = WIDTH - 10;
      boolean showTrail = this.trail.get() && target != null;
      if (target == null) {
         PvpCard.begin(ctx, this.spot, this.scale.get(), WIDTH, 9);
         CardText.draw(ctx, "No target", 0.0F, 0.0F, PvpCard.dim(), true);
         PvpCard.end(ctx);
      } else {
         PvpCard.begin(ctx, this.spot, this.scale.get(), WIDTH, showTrail ? 44 : 32);
         PlayerFaceExtractor.extractRenderState(ctx, target instanceof AbstractClientPlayer player ? player.getSkin() : DefaultPlayerSkin.getDefaultSkin(), 0, 0, 9, -1);
         int tenths = Math.round(this.mc.player.distanceTo(target) * 10.0F);
         if (tenths != this.lastDistance) {
            this.lastDistance = tenths;
            this.distanceText = PvpCard.tenths(tenths / 10.0F) + "m";
         }

         int popped = CombatState.pops(target);
         if (popped != this.lastPops) {
            this.lastPops = popped;
            this.popText = popped + (popped == 1 ? " POP" : " POPS");
         }

         int badgeLeft = popped > 0 ? inner - PvpCard.badgeWidth(this.popText) - 4 : inner;
         FormattedCharSequence name = CardText.clip(Component.literal(target.getName().getString()), badgeLeft - 12 - CardText.width(this.distanceText) - 4);
         CardText.draw(ctx, name, 12.0F, 0.0F, PvpCard.text(), true);
         CardText.draw(ctx, this.distanceText, (float)(12 + CardText.width(name) + 4), 0.0F, PvpCard.dim(), true);
         if (popped > 0) {
            PvpCard.badge(ctx, this.popText, inner, 0, PvpCard.warn(), PvpCard.ink(PvpCard.warn()));
         }

         PvpCard.healthRow(ctx, target, 12, inner);
         int slot = inner / PvpCard.ARMOUR.length;

         for (int i = 0; i < PvpCard.ARMOUR.length; i++) {
            ItemStack stack = target.getItemBySlot(PvpCard.ARMOUR[i]);
            int x = i * slot;
            int y = 24;
            if (stack.isEmpty()) {
               CardText.draw(ctx, "-", (float)(x + 2), (float)y, PvpCard.dim(), true);
            } else {
               PvpCard.item(ctx, stack, x, y);
               int left = PvpCard.durability(stack);
               if (left >= 0) {
                  CardText.draw(ctx, PvpCard.percent(left), (float)(x + 8 + 3), (float)y, PvpCard.durabilityText(left), true);
               }
            }
         }

         if (showTrail) {
            this.rebuildTrail();
            int y = 36;
            if (!this.trailText.isEmpty()) {
               float fresh = Math.max(CombatState.trailFresh(0), 0.35F);
               CardText.draw(ctx, this.trailText, 0.0F, (float)y, fade(PvpCard.alarm(), fresh), true);
            } else {
               CardText.draw(ctx, CombatState.inCombat() ? this.fightText : "no hits yet", 0.0F, (float)y, PvpCard.dim(), true);
            }
         }

         PvpCard.end(ctx);
      }
   }

   private static int fade(int argb, float alpha) {
      int a = Math.round(((argb >>> 24) & 0xFF) * Math.max(0.0F, Math.min(1.0F, alpha)));
      return (a << 24) | (argb & 0xFFFFFF);
   }
}
