package com.jfant.specter.gui.theme;

import static com.jfant.specter.gui.theme.Token.*;

/**
 * A fully resolved theme: every token filled in and every param set. Mutable on purpose: the manager keeps a handful
 * of these preallocated and lerps between them while cross-fading, so no frame allocates.
 */
public final class Palette {
   public final int[] colors = new int[Token.COUNT];
   /** Param values by ordinal. Booleans are 0/1, enums are the constant's ordinal. */
   public final float[] params = new float[Param.ALL.length];

   public Palette() {
      for (Param p : Param.ALL) this.params[p.ordinal()] = (float)p.def;
   }

   public int get(Token t) {
      return this.colors[t.ordinal()];
   }

   public float param(Param p) {
      return this.params[p.ordinal()];
   }

   public boolean flag(Param p) {
      return this.params[p.ordinal()] >= 0.5F;
   }

   @SuppressWarnings("unchecked")
   public <E extends Enum<E>> E choice(Param p) {
      Enum<?>[] all = p.choices();
      int i = Math.clamp(Math.round(this.params[p.ordinal()]), 0, all.length - 1);
      return (E)all[i];
   }

   public Palette copy(Palette from) {
      System.arraycopy(from.colors, 0, this.colors, 0, this.colors.length);
      System.arraycopy(from.params, 0, this.params, 0, this.params.length);
      return this;
   }

   /** this = a..b at k (colours per channel, floats linear, flags and enums switch half way). No allocation. */
   public void lerp(Palette a, Palette b, float k) {
      for (int i = 0; i < this.colors.length; i++) this.colors[i] = mix(a.colors[i], b.colors[i], k);
      for (Param p : Param.ALL) {
         int i = p.ordinal();
         this.params[i] = p.kind == Param.Kind.FLOAT ? a.params[i] + (b.params[i] - a.params[i]) * k : (k < 0.5F ? a.params[i] : b.params[i]);
      }
   }

   /**
    * Fills every token that is not {@code set} from the ones above it. {@code colors} already holds the theme's own
    * values for the set ones, {@code params} the resolved params.
    */
   public void derive(boolean[] set) {
      boolean light = this.flag(Param.LIGHT);
      int[] c = this.colors;
      for (Token t : Token.ALL) {
         int i = t.ordinal();
         if (set[i]) continue;
         c[i] = switch (t) {
            case BG_TOP -> 0xAA3C1B6C;
            case BG_BOTTOM -> 0xB827104C;
            case BORDER -> 0xD87F3FB2;
            case ACCENT -> 0xFFFF6EC7;
            case ACCENT2 -> 0xFFC860E0;
            case TEXT -> 0xFFE2D4F7;
            case TEXT_DIM -> 0xFFC0ADDD;
            case SURFACE -> withAlpha(mix(c(BG_TOP), c(TEXT), 0.05F), Math.max(c(BG_TOP) >>> 24, 0xD0));
            case CARD -> withAlpha(c(TEXT), light ? 0x0C : 0x10);
            case CARD_HOVER -> light ? withAlpha(c(TEXT), 0x16) : 0x22FFFFFF;
            case WASH -> light ? withAlpha(c(TEXT), 0x18) : 0x24FFFFFF;
            case CARD_ACTIVE -> withAlpha(c(ACCENT), 0x38);
            case INSET -> light ? withAlpha(mix(c(BG_BOTTOM), 0xFFFFFFFF, 0.5F), 0xE0) : withAlpha(mix(c(BG_BOTTOM), 0xFF000000, 0.45F), 0xA8);
            case FIELD -> light ? withAlpha(mix(c(BG_BOTTOM), 0xFFFFFFFF, 0.7F), 0xE6) : withAlpha(mix(c(BG_BOTTOM), 0xFF000000, 0.6F), 0xA0);
            case MENU -> light ? withAlpha(c(TEXT), 0x10) : 0x38000000;
            case OVERLAY -> light ? 0x4D1B2A3D : 0x73000000;
            case BACKDROP -> 0x40000000;
            case TOOLTIP -> withAlpha(c(SURFACE), 0xF0);
            case BORDER_INNER -> withAlpha(c(TEXT), 0x22);
            case SMOOTH_FRAME -> c(BORDER);
            case EDGE -> withAlpha(c(BORDER), Math.max(0x60, Math.min(0xB0, (c(BORDER) >>> 24) + 0x30)));
            case DIVIDER -> withAlpha(c(TEXT), 0x1E);
            case SHEEN -> light ? 0x40FFFFFF : 0x16FFFFFF;
            case ACCENT_TEXT -> luminance(c(ACCENT)) > 0.55F ? 0xFF121216 : 0xFFFFFFFF;
            case ACCENT_SOFT -> withAlpha(c(ACCENT), 0x40);
            case ACCENT_DEEP -> mix(c(ACCENT), 0xFF000000, 0.2F);
            case GLOW -> withAlpha(c(ACCENT), 0x55);
            case TEXT_STRONG -> light ? mix(c(TEXT), 0xFF000000, 0.3F) : 0xFFFFFFFF;
            case TEXT_MUTED -> mix(c(TEXT_DIM), c(BG_BOTTOM) | 0xFF000000, 0.35F);
            case TITLE -> mix(c(TEXT), c(ACCENT), 0.22F);
            case SUCCESS -> 0xFF3DD68C;
            case WARN -> 0xFFFFAA33;
            case DANGER -> 0xFFFF5566;
            case INFO -> c(ACCENT);
            // Owner rule: switches read green (on) and red (off) in every theme; themes may only tune the shade.
            case TOGGLE_ON -> 0xFF3DD68C;
            case TOGGLE_OFF -> 0xFFE5484D;
            case KNOB -> light ? 0xFFFFFFFF : 0xFFF6F4FA;
            case TRACK_OFF -> mix(c(INSET) | 0xFF000000, c(TEXT), 0.12F) | 0xFF000000;
            case SLIDER_TRACK -> (light ? mix(c(BG_BOTTOM), c(TEXT), 0.12F) : mix(c(BG_BOTTOM), 0xFF000000, 0.55F)) | 0xFF000000;
            case SLIDER_TRACK2 -> mix(c(SLIDER_TRACK), c(TEXT), 0.05F) | 0xFF000000;
            case SCROLLBAR -> withAlpha(c(TEXT), 0xA0);
            case BUTTON_TOP -> light ? withAlpha(c(ACCENT), 0x30) : withAlpha(mix(c(ACCENT2), c(BG_TOP) | 0xFF000000, 0.5F), 0x60);
            case BUTTON_BOTTOM -> light ? withAlpha(c(ACCENT), 0x20) : withAlpha(mix(c(ACCENT2), c(BG_TOP) | 0xFF000000, 0.65F), 0x40);
            case BUTTON_HOVER -> light ? withAlpha(c(ACCENT), 0x48) : withAlpha(mix(c(ACCENT2), c(BG_TOP) | 0xFF000000, 0.25F), 0x80);
            case BUTTON_PRESS -> light ? withAlpha(c(ACCENT), 0x70) : withAlpha(mix(c(ACCENT2), 0xFFFFFFFF, 0.15F), 0xA0);
            case HEADER_TOP -> light ? withAlpha(c(ACCENT), 0x30) : withAlpha(mix(c(ACCENT2), c(BG_TOP) | 0xFF000000, 0.3F), 0x48);
            case HEADER_BOTTOM -> light ? withAlpha(c(ACCENT), 0x18) : withAlpha(mix(c(ACCENT2), c(BG_TOP) | 0xFF000000, 0.55F), 0x28);
            case HEADER_HOVER_TOP -> light ? withAlpha(c(ACCENT), 0x48) : withAlpha(mix(c(ACCENT2), 0xFFFFFFFF, 0.1F), 0x70);
            case HEADER_HOVER_BOTTOM -> light ? withAlpha(c(ACCENT), 0x30) : withAlpha(mix(c(ACCENT2), c(BG_TOP) | 0xFF000000, 0.45F), 0x50);
            case HUD_BG -> c(BG_TOP);
            case HUD_BG_BOTTOM -> c(BG_BOTTOM);
            case HUD_BORDER -> c(BORDER);
            case HUD_TEXT -> c(TEXT);
            case HUD_LABEL -> c(TITLE);
            case HUD_DIM -> c(TEXT_DIM);
            case HEALTH -> 0xFFE04848;
            case ABSORPTION -> 0xFFF2C94C;
            case GLINT -> mix(c(TEXT), c(ACCENT), 0.4F) | 0xFF000000;
            case SPARKLE -> mix(0xFFFFFFFF, c(ACCENT), 0.15F);
            case PLUS_ACCENT -> mix(0xFFFF5C7A, c(ACCENT), 0.25F);
         };
      }

      float glass = this.param(Param.GLASS);
      if (glass != 1.0F) {
         for (Token t : GLASSY) {
            int v = c[t.ordinal()];
            c[t.ordinal()] = withAlpha(v, Math.clamp(Math.round((v >>> 24) * glass), 0, 255));
         }
      }
   }

   private static final Token[] GLASSY = {BG_TOP, BG_BOTTOM, SURFACE, HUD_BG, HUD_BG_BOTTOM};

   private int c(Token t) {
      return this.colors[t.ordinal()];
   }

   // ---- colour math -------------------------------------------------------------------------------------------

   public static int mix(int a, int b, float t) {
      if (t <= 0.0F || a == b) return a;
      if (t >= 1.0F) return b;
      int out = 0;
      for (int shift = 0; shift < 32; shift += 8) {
         int x = a >>> shift & 0xFF;
         int y = b >>> shift & 0xFF;
         out |= Math.round(x + (y - x) * t) << shift;
      }
      return out;
   }

   public static int withAlpha(int color, int alpha) {
      return (alpha & 0xFF) << 24 | color & 0xFFFFFF;
   }

   /** Scales a colour's alpha by k (0..1). */
   public static int fade(int color, float k) {
      if (k >= 1.0F) return color;
      return Math.round((color >>> 24) * Math.max(0.0F, k)) << 24 | color & 0xFFFFFF;
   }

   public static float luminance(int c) {
      return (0.2126F * lin(c >> 16 & 0xFF) + 0.7152F * lin(c >> 8 & 0xFF) + 0.0722F * lin(c & 0xFF));
   }

   private static float lin(int v) {
      float s = v / 255.0F;
      return s <= 0.04045F ? s / 12.92F : (float)Math.pow((s + 0.055F) / 1.055F, 2.4);
   }

   /** HSL (h 0..1) to opaque RGB. */
   public static int hsl(float h, float s, float l) {
      h = h - (float)Math.floor(h);
      float q = l < 0.5F ? l * (1 + s) : l + s - l * s;
      float p = 2 * l - q;
      int r = Math.round(hue(p, q, h + 1F / 3) * 255);
      int g = Math.round(hue(p, q, h) * 255);
      int b = Math.round(hue(p, q, h - 1F / 3) * 255);
      return 0xFF000000 | r << 16 | g << 8 | b;
   }

   private static float hue(float p, float q, float t) {
      if (t < 0) t += 1;
      if (t > 1) t -= 1;
      if (t < 1F / 6) return p + (q - p) * 6 * t;
      if (t < 0.5F) return q;
      if (t < 2F / 3) return p + (q - p) * (2F / 3 - t) * 6;
      return p;
   }

   /** RGB to {h, s, l}. */
   public static float[] toHsl(int c) {
      float r = (c >> 16 & 0xFF) / 255F, g = (c >> 8 & 0xFF) / 255F, b = (c & 0xFF) / 255F;
      float max = Math.max(r, Math.max(g, b)), min = Math.min(r, Math.min(g, b));
      float l = (max + min) / 2, h = 0, s = 0;
      if (max != min) {
         float d = max - min;
         s = l > 0.5F ? d / (2 - max - min) : d / (max + min);
         if (max == r) h = (g - b) / d + (g < b ? 6 : 0);
         else if (max == g) h = (b - r) / d + 2;
         else h = (r - g) / d + 4;
         h /= 6;
      }
      return new float[]{h, s, l};
   }
}
