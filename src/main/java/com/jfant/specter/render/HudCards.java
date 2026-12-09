package com.jfant.specter.render;

import com.jfant.specter.gui.theme.Pal;
import com.jfant.specter.gui.theme.Param;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.joml.Matrix3x2fStack;

/**
 * HUD card backgrounds in the HUD styles (Glass, Rounded, Minimal, Compact, Borderless, Accent, Outline). Every colour
 * comes from {@link Pal}; the card's opacity multiplies the background only, never the text.
 */
public final class HudCards {
   /** What a card asks for: the theme's HUD style (Theme) or one of the styles. */
   public enum CardStyle {
      Theme,
      Glass,
      Rounded,
      Minimal,
      Compact,
      Borderless,
      Accent,
      Outline;

      Param.HudStyle style() {
         return Param.HudStyle.valueOf(this.name());
      }
   }

   /** The style each card looks best in when the theme says Auto. */
   private static final Map<String, Param.HudStyle> RECOMMENDED = Map.ofEntries(
      Map.entry("module-list", Param.HudStyle.Minimal),
      Map.entry("armor-hud", Param.HudStyle.Compact),
      Map.entry("totem-counter", Param.HudStyle.Compact),
      Map.entry("inventory-counter", Param.HudStyle.Compact),
      Map.entry("combat-strip", Param.HudStyle.Compact),
      Map.entry("opponent-stats", Param.HudStyle.Rounded),
      Map.entry("spotify-hud", Param.HudStyle.Rounded),
      Map.entry("anticheat-alerts", Param.HudStyle.Accent),
      Map.entry("staff-watch", Param.HudStyle.Accent),
      Map.entry("anti-vanish", Param.HudStyle.Accent),
      Map.entry("where-are-you", Param.HudStyle.Glass),
      Map.entry("media-base-finder", Param.HudStyle.Glass),
      Map.entry("ghost-freecam", Param.HudStyle.Minimal)
   );

   private HudCards() {
   }

   /** The style a card is drawn in now. Never Auto. */
   public static Param.HudStyle style(CardSpot spot) {
      CardStyle own = spot == null ? CardStyle.Theme : spot.cardStyle();
      if (own != CardStyle.Theme) return own.style();
      Param.HudStyle theme = Pal.hudStyle;
      if (theme != Param.HudStyle.Auto) return theme;
      if (spot == null) return Param.HudStyle.Glass;
      return RECOMMENDED.getOrDefault(spot.owner().name, Param.HudStyle.Glass);
   }

   public static float opacity(CardSpot spot) {
      return Math.clamp((spot == null ? 1.0F : spot.cardOpacity()) * Pal.hudOpacity, 0.0F, 1.0F);
   }

   /** Inner padding for a style. */
   public static int pad(Param.HudStyle style) {
      return switch (style) {
         case Minimal -> 2;
         case Compact -> 3;
         case Outline -> 4;
         default -> 5;
      };
   }

   /** Like {@code PvpCard.begin}: places the card, pushes the pose, draws the background, translates by the padding (5). */
   public static void begin(GuiGraphicsExtractor ctx, CardSpot spot, double scale, int width, int innerHeight) {
      int height = innerHeight + 10;
      float sc = (float)scale;
      spot.place(width * sc, height * sc);
      Matrix3x2fStack matrices = ctx.pose();
      matrices.pushMatrix();
      matrices.translate(Math.round(spot.x()), Math.round(spot.y()));
      matrices.scale(sc, sc);
      background(ctx, spot, 0, 0, width, height);
      matrices.translate(5.0F, 5.0F);
   }

   public static void end(GuiGraphicsExtractor ctx) {
      ctx.pose().popMatrix();
   }

   public static void background(GuiGraphicsExtractor ctx, CardSpot spot, int l, int t, int r, int b) {
      draw(ctx, style(spot), opacity(spot), l, t, r, b, Pal.accent, Pal.accent2);
   }

   /**
    * One row of a list card (Module List): Glass keeps the old bubble, Minimal is a 1 px accent bar on the screen-edge
    * side, Accent puts its bar on that side, the rest draw their style.
    */
   public static void row(GuiGraphicsExtractor ctx, CardSpot spot, int l, int t, int r, int b, boolean right) {
      Param.HudStyle style = style(spot);
      float opacity = opacity(spot);
      switch (style) {
         case Glass -> {
            if (opacity >= 0.995F) {
               PurpleCard.bubble(ctx, l, t, r, b);
            } else {
               QuadBatch.pushAlpha(opacity);
               try {
                  PurpleCard.bubble(ctx, l, t, r, b);
               } finally {
                  QuadBatch.popAlpha();
               }
            }
         }
         case Minimal -> {
            int x = right ? r - 1 : l;
            PurpleCard.fillRounded(ctx, x, t + 2, x + 1, b - 2, 0, 15, Pal.accent, Pal.accent2);
         }
         case Accent -> {
            PurpleCard.fillRounded(ctx, l, t, r, b, PurpleCard.radiusSmall(), 15, fade(Pal.hudBg, opacity), fade(Pal.hudBgBottom, opacity));
            int x = right ? r - 2 : l;
            PurpleCard.fillRounded(ctx, x, t + 2, x + 2, b - 2, 1, 15, Pal.accent, Pal.accent2);
         }
         default -> draw(ctx, style, opacity, l, t, r, b, Pal.accent, Pal.accent2);
      }
   }

   /** A toast background: the theme's HUD style (Auto keeps the Glass card) with the bar in {@code bar}. */
   public static void toast(GuiGraphicsExtractor ctx, int l, int t, int r, int b, int bar) {
      Param.HudStyle style = Pal.hudStyle == Param.HudStyle.Auto ? Param.HudStyle.Glass : Pal.hudStyle;
      draw(ctx, style, Pal.hudOpacity, l, t, r, b, bar, bar);
   }

   /** Accent style with a bar in a given colour (toasts: the kind colour). */
   public static void accent(GuiGraphicsExtractor ctx, int l, int t, int r, int b, int bar) {
      draw(ctx, Param.HudStyle.Accent, Pal.hudOpacity, l, t, r, b, bar, bar);
   }

   /** Draws one style. Public so the HUD editor's style chips can show a sample of each. */
   public static void draw(GuiGraphicsExtractor ctx, Param.HudStyle style, float opacity, int l, int t, int r, int b, int bar, int bar2) {
      if (r <= l || b <= t) return;
      int radius = PurpleCard.radius();
      switch (style) {
         case Minimal -> {
         }
         case Rounded -> {
            int rr = radius + 2;
            if (Pal.shadow > 0.01F) {
               PurpleCard.shadow(ctx, l, t, r, b, rr, Pal.shadowSize, Pal.a(0xFF000000, Math.round(0x80 * Pal.shadow * opacity)), 1.5F);
            }

            int fill = withMinAlpha(Pal.surface, 0xE0);
            PurpleCard.fillRounded(ctx, l, t, r, b, rr, 15, fade(fill, opacity), fade(Pal.mix(fill, Pal.hudBgBottom, 0.35F), opacity));
         }
         case Compact -> {
            int rs = PurpleCard.radiusSmall();
            PurpleCard.fillRounded(ctx, l, t, r, b, rs, 15, fade(Pal.hudBg, 0.85F * opacity), fade(Pal.hudBgBottom, 0.85F * opacity));
            PurpleCard.strokeRounded(ctx, l, t, r, b, rs, fade(Pal.divider, opacity), fade(Pal.divider, opacity));
         }
         case Borderless -> PurpleCard.fillRounded(ctx, l, t, r, b, radius, 15, fade(Pal.hudBg, opacity), fade(Pal.hudBgBottom, opacity));
         case Accent -> {
            PurpleCard.fillRounded(ctx, l, t, r, b, radius, 15, fade(Pal.hudBg, opacity), fade(Pal.hudBgBottom, opacity));
            boolean tall = b - t > r - l;
            if (tall) {
               PurpleCard.fillRounded(ctx, l, t + 2, l + 2, b - 2, 1, 15, bar, bar2);
               PurpleCard.fillRoundedH(ctx, l + 2, t + 2, l + 10, b - 2, 0, 15, fade(Pal.accentSoft, 0.6F * opacity), Pal.a(Pal.accentSoft, 0));
            } else {
               PurpleCard.fillRoundedH(ctx, l + 2, t, r - 2, t + 2, 1, 15, bar, bar2);
               PurpleCard.fillRounded(ctx, l + 2, t + 2, r - 2, t + 8, 0, 15, fade(Pal.accentSoft, 0.6F * opacity), Pal.a(Pal.accentSoft, 0));
            }
         }
         case Outline -> {
            PurpleCard.fillRounded(ctx, l, t, r, b, radius, 15, fade(Pal.hudBg, 0.25F * opacity), fade(Pal.hudBgBottom, 0.25F * opacity));
            int edge = fade(Pal.accent, 0.7F * Math.max(0.4F, opacity));
            PurpleCard.strokeRounded(ctx, l, t, r, b, radius, edge, edge);
         }
         default -> {
            // Glass: today's card, themed
            if (opacity >= 0.995F) {
               PurpleCard.card(ctx, l, t, r, b);
            } else {
               QuadBatch.pushAlpha(opacity);
               try {
                  PurpleCard.card(ctx, l, t, r, b);
               } finally {
                  QuadBatch.popAlpha();
               }
            }
         }
      }
   }

   private static int fade(int color, float k) {
      return Pal.fade(color, k);
   }

   private static int withMinAlpha(int color, int min) {
      int a = color >>> 24;
      return a >= min ? color : (color & 0xFFFFFF) | min << 24;
   }

   /** Minimal style wants a text shadow even when the theme turns shadows off. */
   public static boolean textShadow(CardSpot spot) {
      return Pal.textShadow || style(spot) == Param.HudStyle.Minimal;
   }
}
