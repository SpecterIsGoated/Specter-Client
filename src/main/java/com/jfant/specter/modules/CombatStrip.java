package com.jfant.specter.modules;

import com.jfant.specter.SpecterClientAddon;
import com.jfant.specter.core.events.render.Render2DEvent;
import com.jfant.specter.core.settings.BoolSetting;
import com.jfant.specter.core.settings.DoubleSetting;
import com.jfant.specter.core.settings.Setting;
import com.jfant.specter.core.settings.SettingGroup;
import com.jfant.specter.core.systems.modules.Module;
import com.jfant.specter.pvp.PvpCard;
import com.jfant.specter.render.CardSpot;
import com.jfant.specter.render.CardText;
import com.jfant.specter.render.Corner;
import java.util.HashMap;
import java.util.Map;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Combat strip: your swing charge, the cooldowns that matter in a fight (pearl, wind charge, chorus fruit, shield,
 * golden apple) and your potion effects with the time left. A card like the others, only drawn while there is
 * something to show.
 */
public class CombatStrip extends Module {
   private static final int WIDTH = 124;
   private static final int INNER = WIDTH - 10;
   private static final int MAX_EFFECTS = 6;
   private static Item[] watched;
   private static ItemStack[] shown;

   private final SettingGroup sgGeneral = this.settings.getDefaultGroup();
   private final SettingGroup sgPosition = this.settings.createGroup("Position");
   private final Setting<Boolean> swing = this.sgGeneral
      .add(new BoolSetting.Builder().name("swing-charge").description("A bar for how full your attack swing is, while it is charging.").defaultValue(true).build());
   private final Setting<Boolean> cooldowns = this.sgGeneral
      .add(new BoolSetting.Builder().name("item-cooldowns").description("Show pearl, wind charge, chorus fruit, shield and golden apple cooldowns.").defaultValue(true).build());
   private final Setting<Boolean> effects = this.sgGeneral
      .add(new BoolSetting.Builder().name("effects").description("Show your potion effects with the time left.").defaultValue(true).build());
   private final CardSpot spot = new CardSpot(this, this.sgPosition, Corner.BottomRight, 4, 60);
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
   private final Map<Long, String> nameCache = new HashMap<>();
   private final String[] times = new String[3601];

   public CombatStrip() {
      super(SpecterClientAddon.HUD, "combat-strip", "A card with your swing charge, the item cooldowns that matter in a fight and your potion effects with their time left.");
   }

   private static void init() {
      if (watched != null) return;
      watched = new Item[] {Items.ENDER_PEARL, Items.WIND_CHARGE, Items.CHORUS_FRUIT, Items.SHIELD, Items.ENCHANTED_GOLDEN_APPLE, Items.GOLDEN_APPLE};
      shown = new ItemStack[watched.length];
      for (int i = 0; i < watched.length; i++) shown[i] = new ItemStack(watched[i]);
   }

   @EventHandler
   private void onRender2D(Render2DEvent event) {
      if (!PvpCard.visible() || this.mc.player == null) return;
      init();
      float charge = this.swing.get() ? this.mc.player.getAttackStrengthScale(0.0F) : 1.0F;
      boolean showSwing = charge < 0.999F;
      int coolCount = 0;
      if (this.cooldowns.get()) {
         for (int i = 0; i < shown.length; i++) {
            if (this.mc.player.getCooldowns().isOnCooldown(shown[i])) coolCount++;
         }
      }

      int effectCount = 0;
      if (this.effects.get()) {
         for (MobEffectInstance instance : this.mc.player.getActiveEffects()) {
            effectCount++;
            if (effectCount >= MAX_EFFECTS) break;
         }
      }

      int rows = (showSwing ? 1 : 0) + coolCount + effectCount;
      if (rows == 0) return;
      GuiGraphicsExtractor ctx = event.graphics;
      PvpCard.begin(ctx, this.spot, this.scale.get(), WIDTH, rows * 10 - 2);
      int y = 0;
      if (showSwing) {
         PurpleBar.draw(ctx, 0, y + 1, INNER, charge);
         y += 10;
      }

      for (int i = 0; i < shown.length && coolCount > 0; i++) {
         if (this.mc.player.getCooldowns().isOnCooldown(shown[i])) {
            PvpCard.item(ctx, shown[i], 0, y);
            float left = this.mc.player.getCooldowns().getCooldownPercent(shown[i], 0.0F);
            PurpleBar.draw(ctx, 12, y + 1, INNER - 12, 1.0F - left);
            y += 10;
         }
      }

      int drawn = 0;
      for (MobEffectInstance instance : this.mc.player.getActiveEffects()) {
         if (drawn++ >= MAX_EFFECTS || !this.effects.get()) break;
         boolean bad = !instance.getEffect().value().isBeneficial();
         CardText.draw(ctx, this.name(instance), 0.0F, (float)y, bad ? PvpCard.alarm() : PvpCard.text(), true);
         String time = instance.isInfiniteDuration() ? "inf" : this.time(instance.getDuration() / 20);
         CardText.draw(ctx, time, (float)(INNER - CardText.width(time)), (float)y, instance.getDuration() < 200 && !instance.isInfiniteDuration() ? PvpCard.warn() : PvpCard.dim(), true);
         y += 10;
      }

      PvpCard.end(ctx);
   }

   private String name(MobEffectInstance instance) {
      Holder<MobEffect> holder = instance.getEffect();
      long key = ((long)System.identityHashCode(holder.value()) << 8) | (instance.getAmplifier() & 0xFF);
      String text = this.nameCache.get(key);
      if (text == null) {
         String base = holder.value().getDisplayName().getString();
         text = instance.getAmplifier() > 0 ? base + " " + (instance.getAmplifier() + 1) : base;
         this.nameCache.put(key, text);
      }
      return text;
   }

   private String time(int seconds) {
      int s = Math.max(0, Math.min(3600, seconds));
      String text = this.times[s];
      if (text == null) text = this.times[s] = (s / 60) + ":" + (s % 60 < 10 ? "0" : "") + (s % 60);
      return text;
   }

   /** The same rounded bar as the health bar, filled by {@code fraction}. */
   private static final class PurpleBar {
      private static void draw(GuiGraphicsExtractor ctx, int x, int y, int width, float fraction) {
         int fill = Math.round(width * Math.max(0.0F, Math.min(1.0F, fraction)));
         ctx.fill(x, y, x + width, y + 5, PvpCard.track());
         if (fill > 0) ctx.fill(x, y, x + fill, y + 5, fraction >= 1.0F ? PvpCard.good() : PvpCard.warn());
      }
   }
}
