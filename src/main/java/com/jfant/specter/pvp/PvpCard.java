package com.jfant.specter.pvp;

import com.jfant.specter.core.SpecterCore;
import com.jfant.specter.gui.theme.Pal;
import com.jfant.specter.render.CardSpot;
import com.jfant.specter.render.CardText;
import com.jfant.specter.render.PurpleCard;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3x2fStack;

public final class PvpCard {
   // every colour is read from the active theme when it is drawn, never stored
   public static int good() {
      return Pal.success;
   }

   public static int warn() {
      return Pal.warn;
   }

   public static int alarm() {
      return Pal.danger;
   }

   public static int absorption() {
      return Pal.absorption;
   }

   public static int health() {
      return Pal.health;
   }

   public static int track() {
      return Pal.inset;
   }

   public static int text() {
      return Pal.hudText;
   }

   public static int label() {
      return Pal.hudLabel;
   }

   public static int dim() {
      return Pal.hudDim;
   }

   /** Readable text on a coloured fill: dark on light fills, the theme text on dark ones. */
   public static int ink(int fill) {
      double l = 0.2126 * ((fill >> 16) & 255) + 0.7152 * ((fill >> 8) & 255) + 0.0722 * (fill & 255);
      return l > 140.0 ? (Pal.bgBottom | 0xFF000000) : Pal.hudText;
   }
   public static final int PAD = 5;
   public static final int LINE = 12;
   public static final int ICON = 8;
   public static final int BAR = 5;
   public static final EquipmentSlot[] ARMOUR = new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
   public static final int LEFT_OF_HOTBAR = 123;
   public static final int RIGHT_OF_HOTBAR = 94;

   public static int startWidth(int width) {
      return (int)Math.round(width * 0.65);
   }

   private PvpCard() {
   }

   public static boolean visible() {
      return SpecterCore.mc.player != null
         && SpecterCore.mc.level != null
         && !SpecterCore.mc.gui.hud.isHidden()
         && !SpecterCore.mc.debugEntries.isOverlayVisible();
   }

   public static void begin(GuiGraphicsExtractor ctx, CardSpot spot, double scale, int width, int innerHeight) {
      // the background follows the card's HUD style (Themes > HUD style, or the card's own)
      com.jfant.specter.render.HudCards.begin(ctx, spot, scale, width, innerHeight);
   }

   public static void end(GuiGraphicsExtractor ctx) {
      ctx.pose().popMatrix();
   }

   private static final String[] HEALTH_TEXT = new String[1201];
   private static final String[] ABSORPTION_TEXT = new String[101];

   /** "12.5" without allocating a new string every frame. */
   private static final String[] PERCENT_TEXT = new String[101];

   public static String percent(int value) {
      int i = Math.max(0, Math.min(100, value));
      String text = PERCENT_TEXT[i];
      if (text == null) text = PERCENT_TEXT[i] = i + "%";
      return text;
   }

   public static String tenths(float value) {
      int i = Math.max(0, Math.min(1200, Math.round(value * 10.0F)));
      String text = HEALTH_TEXT[i];
      if (text == null) text = HEALTH_TEXT[i] = (i / 10) + "." + (i % 10);
      return text;
   }

   private static String plus(float value) {
      int i = Math.max(0, Math.min(100, Math.round(value)));
      String text = ABSORPTION_TEXT[i];
      if (text == null) text = ABSORPTION_TEXT[i] = "+" + i;
      return text;
   }

   public static void healthText(GuiGraphicsExtractor ctx, LivingEntity entity, int right, int y) {
      float absorption = entity.getAbsorptionAmount();
      String extra = absorption > 0.0F ? plus(absorption) : "";
      String health = tenths(entity.getHealth());
      int x = right - CardText.width(extra);
      if (!extra.isEmpty()) {
         CardText.draw(ctx, extra, (float)x, (float)y, absorption(), true);
      }

      x -= CardText.width(health) + (extra.isEmpty() ? 0 : 3);
      CardText.draw(ctx, health, (float)x, (float)y, healthColor(entity.getHealth()), true);
   }

   public static void healthRow(GuiGraphicsExtractor ctx, LivingEntity entity, int y, int inner) {
      int textRoom = CardText.width("20.0") + CardText.width("+16") + 7;
      bar(ctx, 0, y + 2, inner - textRoom, entity);
      healthText(ctx, entity, inner, y);
   }

   public static void bar(GuiGraphicsExtractor ctx, int x, int y, int width, LivingEntity entity) {
      float max = Math.max(1.0F, entity.getMaxHealth());
      int red = Math.round(width * Math.min(1.0F, entity.getHealth() / max));
      int gold = Math.min(width - red, Math.round(width * entity.getAbsorptionAmount() / max));
      PurpleCard.fillRounded(ctx, x, y, x + width, y + 5, 2, 15, track(), track());
      if (red > 0) {
         ctx.fill(x, y, x + red, y + 5, health());
      }

      if (gold > 0) {
         ctx.fill(x + red, y, x + red + gold, y + 5, absorption());
      }
   }

   public static int word(GuiGraphicsExtractor ctx, String text, int x, int color) {
      CardText.draw(ctx, text, (float)x, 0.0F, color, true);
      return x + CardText.width(text) + 4;
   }

   public static int badgeWidth(String text) {
      return CardText.width(text) + 6;
   }

   public static void badge(GuiGraphicsExtractor ctx, String text, int right, int y, int fill, int textColor) {
      int left = right - badgeWidth(text);
      PurpleCard.fillRounded(ctx, left, y - 1, right, y + 9, 2, 15, fill, fill);
      CardText.draw(ctx, text, (float)(left + 3), (float)y, textColor, false);
   }

   public static void item(GuiGraphicsExtractor ctx, ItemStack stack, int x, int y) {
      Matrix3x2fStack matrices = ctx.pose();
      matrices.pushMatrix();
      matrices.translate(x, y);
      matrices.scale(0.5F, 0.5F);
      ctx.item(stack, 0, 0);
      matrices.popMatrix();
   }

   public static int durability(ItemStack stack) {
      return !stack.isDamageableItem() ? -1 : Math.round(100.0F * (stack.getMaxDamage() - stack.getDamageValue()) / stack.getMaxDamage());
   }

   public static int durabilityBar(int percent) {
      return percent > 50 ? good() : (percent > 20 ? warn() : alarm());
   }

   public static int durabilityText(int percent) {
      return percent > 50 ? text() : (percent > 20 ? warn() : alarm());
   }

   public static int healthColor(float health) {
      return health > 14.0F ? good() : (health > 7.0F ? warn() : alarm());
   }
}
