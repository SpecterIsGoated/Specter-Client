package com.jfant.specter.render;

import com.jfant.specter.gui.theme.Pal;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Util;

public final class PurpleCard {
   // Theme colours under their old names. Not constants any more: Themes reloads them (see reload()), so read them at
   // draw time and never copy them into a field.
   public static int BACKGROUND_TOP = -1438901396;
   public static int BACKGROUND_BOTTOM = -1205399476;
   public static int FRAME = -662749262;
   public static int FRAME_INNER = 1355258869;
   public static int GLARE = -1714838793;
   private static final int GLARE_ALPHA = 160;
   private static final int GLARE_SWING = 72;
   private static final long SHIMMER_MS = 3200L;

   private static final int SPARKLE_SPACING = 110;
   private static final long SPARKLE_FLARE_MS = 900L;
   private static final long SPARKLE_MIN_MS = 2800L;
   private static final long SPARKLE_MAX_MS = 6500L;
   public static int TITLE = -1065473;
   public static int LABEL = -1911561;
   public static int VALUE = -1;
   public static int DIM = -4149795;
   public static int DIVIDER = 1440926975;
   public static int INSET = -2145973978;
   public static int INSET_EDGE = -1333837902;
   public static final int RADIUS = 4;
   public static final int TOP_LEFT = 1;
   public static final int TOP_RIGHT = 2;
   public static final int BOTTOM_LEFT = 4;
   public static final int BOTTOM_RIGHT = 8;
   public static final int ALL = 15;
   private static final int TEXEL = 2;
   private static QuadBatch open;

   private PurpleCard() {
   }

   /** Called by Pal whenever the live theme changes (also every cross-fade frame). */
   public static void reload() {
      BACKGROUND_TOP = Pal.bgTop;
      BACKGROUND_BOTTOM = Pal.bgBottom;
      FRAME = Pal.border;
      FRAME_INNER = Pal.borderInner;
      GLARE = Pal.a(Pal.glint, 0x99);
      TITLE = Pal.title;
      LABEL = Pal.text;
      VALUE = Pal.textStrong;
      DIM = Pal.textDim;
      DIVIDER = Pal.divider;
      INSET = Pal.inset;
      INSET_EDGE = Pal.edge;
   }

   /** The theme's corner radius for big shapes (cards, panels). */
   public static int radius() {
      return Math.round(Pal.radius);
   }

   /** The theme's small corner radius (controls). */
   public static int radiusSmall() {
      return Math.round(Pal.radiusSmall);
   }

   public static void card(GuiGraphicsExtractor ctx, int left, int top, int right, int bottom) {
      long started = GuiProfile.shapeStart();
      QuadBatch mine = openBatch(ctx);

      try {
         cardShape(ctx, left, top, right, bottom);
      } finally {
         closeBatch(ctx, mine);
         GuiProfile.shapeEnd(started);
      }
   }

   private static void cardShape(GuiGraphicsExtractor ctx, int left, int top, int right, int bottom) {
      if (ShapeStyle.smooth()) {
         cleanGlass(ctx, left, top, right, bottom);
      } else {
         int r = radius();
         fillRounded(ctx, left, top, right, bottom, r, 15, Pal.bgTop, Pal.bgBottom);
         strokeRounded(ctx, left, top, right, bottom, r, Pal.border, Pal.border);
         strokeRounded(ctx, left + 1, top + 1, right - 1, bottom - 1, Math.max(0, r - 1), Pal.borderInner, Pal.borderInner);
         long now = Util.getMillis();
         int first = shimmer(now, 0);
         int second = shimmer(now, 1);
         glint(ctx, left + 8, top + 4, first);
         glint(ctx, left + 6, top + 6, first);
         glint(ctx, left + 4, top + 8, first);
         glint(ctx, right - 6, bottom - 8, second);
         glint(ctx, right - 8, bottom - 6, second);
         int edges = 2 * (right - left + bottom - top);
         sparkles(ctx, left, top, right, bottom, Math.clamp((long)(edges / 110), 2, 6), 2, now);
      }
   }

   public static void bubble(GuiGraphicsExtractor ctx, int left, int top, int right, int bottom) {
      long started = GuiProfile.shapeStart();
      QuadBatch mine = openBatch(ctx);

      try {
         bubbleShape(ctx, left, top, right, bottom);
      } finally {
         closeBatch(ctx, mine);
         GuiProfile.shapeEnd(started);
      }
   }

   private static void bubbleShape(GuiGraphicsExtractor ctx, int left, int top, int right, int bottom) {
      if (ShapeStyle.smooth()) {
         cleanGlass(ctx, left, top, right, bottom);
      } else {
         int r = radius();
         fillRounded(ctx, left, top, right, bottom, r, 15, Pal.bgTop, Pal.bgBottom);
         strokeRounded(ctx, left, top, right, bottom, r, Pal.border, Pal.border);
         strokeRounded(ctx, left + 1, top + 1, right - 1, bottom - 1, Math.max(0, r - 1), Pal.borderInner, Pal.borderInner);
         long now = Util.getMillis();
         int first = shimmer(now, 0);
         int second = shimmer(now, 1);
         rect(ctx, left + 4, top + 2, left + 5, top + 3, first);
         rect(ctx, left + 3, top + 3, left + 4, top + 4, first);
         rect(ctx, left + 2, top + 4, left + 3, top + 5, first);
         rect(ctx, right - 3, bottom - 4, right - 2, bottom - 3, second);
         rect(ctx, right - 4, bottom - 3, right - 3, bottom - 2, second);
         sparkles(ctx, left, top, right, bottom, 1, 1, now);
      }
   }

   private static void cleanGlass(GuiGraphicsExtractor ctx, int left, int top, int right, int bottom) {
      int line = cleanLine(ctx);
      float r = Pal.radius;
      if (Pal.shadow > 0.01F) {
         SoftShadows.shadow(ctx, left, top, right, bottom, r, Pal.shadowSize, Pal.a(0xFF000000, Math.round(0x90 * Pal.shadow)), 1.5F, true);
      }
      SmoothShapes.fill(ctx, left, top, right, bottom, r, 15, Pal.bgTop, Pal.bgBottom);
      SmoothShapes.fill(ctx, left, top, right, top + (bottom - top) * 0.5F, r, 3, Pal.sheen, Pal.sheen & 0xFFFFFF);
      if (Pal.borderWidth > 0.0F) {
         SmoothShapes.ring(ctx, left, top, right, bottom, r, 0, Math.max(1, Math.round(line * Pal.borderWidth)), Pal.smoothFrame, Pal.smoothFrame);
         SmoothShapes.ring(ctx, left, top, right, bottom, r, line, 1, Pal.borderInner, Pal.a(Pal.borderInner, 0x10));
      }
      if (Pal.sparkles) {
         long now = Util.getMillis();
         int edges = 2 * (right - left + bottom - top);
         sparkles(ctx, left, top, right, bottom, Math.clamp((long)(edges / 110), 2, 6), 2, now);
      }
   }

   private static int cleanLine(GuiGraphicsExtractor ctx) {
      float scale = ctx.pose().m00 * Minecraft.getInstance().getWindow().getGuiScale();
      return Math.max(1, Math.round(scale * 0.5F));
   }

   private static void glint(GuiGraphicsExtractor ctx, int x, int y, int color) {
      rect(ctx, x, y, x + 2, y + 2, color);
   }

   private static int shimmer(long now, int corner) {
      double wave = Math.sin(6.283185307179586 * (now % 3200L) / 3200.0 + corner * 2.4);
      int alpha = (int)(160.0 + 72.0 * wave);
      return alpha << 24 | Pal.glint & 0xFFFFFF;
   }

   private static void sparkles(GuiGraphicsExtractor ctx, int left, int top, int right, int bottom, int count, int reach, long now) {
      int width = right - left;
      int height = bottom - top;
      int margin = reach + 2;
      int across = width - 2 * margin;
      int down = height - 2 * margin;
      if (across >= 1 && down >= 1) {
         int seed = width * 73856093 ^ height * 19349663;

         for (int i = 0; i < count; i++) {
            int h = mix(seed + i * 83492791);
            long period = 2800L + (h >>> 16 & 0xFF) * 3700L / 255L;
            long clock = now + (mix(h) & 2147483647) % period;
            long t = clock % period;
            if (t < 900L) {
               float k = (float)Math.sin(3.141592653589793 * t / 900.0);
               int spot = mix(h ^ (int)(clock / period) * -1640531527);
               int x = left + margin + (spot & 65535) % across;
               int y = top + margin + (spot >>> 16) % down;
               star(ctx, x, y, k, reach);
            }
         }
      }
   }

   private static void star(GuiGraphicsExtractor ctx, int x, int y, float k, int reach) {
      rect(ctx, x, y, x + 1, y + 1, sparkle(k));
      int arm = sparkle(k * 0.6F);
      rect(ctx, x - 1, y, x, y + 1, arm);
      rect(ctx, x + 1, y, x + 2, y + 1, arm);
      rect(ctx, x, y - 1, x + 1, y, arm);
      rect(ctx, x, y + 1, x + 1, y + 2, arm);
      if (reach >= 2 && !(k < 0.55F)) {
         int tip = sparkle((k - 0.55F) / 0.45F * 0.35F);
         rect(ctx, x - 2, y, x - 1, y + 1, tip);
         rect(ctx, x + 2, y, x + 3, y + 1, tip);
         rect(ctx, x, y - 2, x + 1, y - 1, tip);
         rect(ctx, x, y + 2, x + 1, y + 3, tip);
      }
   }

   private static int sparkle(float k) {
      return Math.round(Math.clamp(k, 0.0F, 1.0F) * 255.0F) << 24 | Pal.sparkle & 0xFFFFFF;
   }

   private static int mix(int h) {
      h ^= h >>> 16;
      h *= 2146121005;
      h ^= h >>> 15;
      h *= -2073254261;
      return h ^ h >>> 16;
   }

   public static void fillRounded(GuiGraphicsExtractor ctx, int left, int top, int right, int bottom, int radius, int corners, int topColor, int bottomColor) {
      long started = GuiProfile.shapeStart();
      QuadBatch mine = openBatch(ctx);

      try {
         fillRoundedShape(ctx, left, top, right, bottom, radius, corners, topColor, bottomColor);
      } finally {
         closeBatch(ctx, mine);
         GuiProfile.shapeEnd(started);
      }
   }

   private static void fillRoundedShape(GuiGraphicsExtractor ctx, int left, int top, int right, int bottom, int radius, int corners, int topColor, int bottomColor) {
      if (ShapeStyle.smooth()) {
         SmoothShapes.fill(ctx, left, top, right, bottom, radius, corners, topColor, bottomColor);
      } else {
         int height = bottom - top;
         if (right > left && height > 0) {
            int r = Math.min(radius, Math.min(right - left, height) / 2);

            for (int i = 0; i < r; i++) {
               int cut = inset(r, i);
               rect(
                  ctx,
                  left + ((corners & 1) != 0 ? cut : 0),
                  top + i,
                  right - ((corners & 2) != 0 ? cut : 0),
                  top + i + 1,
                  rowColor(topColor, bottomColor, i, height)
               );
               int row = height - 1 - i;
               rect(
                  ctx,
                  left + ((corners & 4) != 0 ? cut : 0),
                  top + row,
                  right - ((corners & 8) != 0 ? cut : 0),
                  top + row + 1,
                  rowColor(topColor, bottomColor, row, height)
               );
            }

            if (height > 2 * r) {
               grad(
                  ctx,
                  left,
                  top + r,
                  right,
                  bottom - r,
                  lerp(topColor, bottomColor, (float)r / height),
                  lerp(topColor, bottomColor, (float)(height - r) / height)
               );
            }
         }
      }
   }

   public static void strokeRounded(GuiGraphicsExtractor ctx, int left, int top, int right, int bottom, int radius, int topColor, int bottomColor) {
      long started = GuiProfile.shapeStart();
      QuadBatch mine = openBatch(ctx);

      try {
         strokeRoundedShape(ctx, left, top, right, bottom, radius, topColor, bottomColor);
      } finally {
         closeBatch(ctx, mine);
         GuiProfile.shapeEnd(started);
      }
   }

   private static void strokeRoundedShape(GuiGraphicsExtractor ctx, int left, int top, int right, int bottom, int radius, int topColor, int bottomColor) {
      if (ShapeStyle.smooth()) {
         SmoothShapes.ring(ctx, left, top, right, bottom, radius, 0, cleanLine(ctx), topColor, bottomColor);
      } else {
         int width = right - left;
         int height = bottom - top;
         if (width > 2 && height > 2) {
            int r = Math.min(radius, Math.min(width, height) / 2);
            int straight = Math.max(r, 1);

            for (int i = 0; i < height; i++) {
               if (i < straight || i >= height - straight) {
                  int color = rowColor(topColor, bottomColor, i, height);
                  int outer = rowInset(r, i, height);
                  if (i != 0 && i != height - 1) {
                     int inner = Math.max(outer + 1, rowInset(r - 1, i - 1, height - 2) + 1);
                     rect(ctx, left + outer, top + i, left + inner, top + i + 1, color);
                     rect(ctx, right - inner, top + i, right - outer, top + i + 1, color);
                  } else {
                     rect(ctx, left + outer, top + i, right - outer, top + i + 1, color);
                  }
               }
            }

            if (height > 2 * straight) {
               int from = lerp(topColor, bottomColor, (float)straight / height);
               int to = lerp(topColor, bottomColor, (float)(height - straight) / height);
               grad(ctx, left, top + straight, left + 1, bottom - straight, from, to);
               grad(ctx, right - 1, top + straight, right, bottom - straight, from, to);
            }
         }
      }
   }

   public static void maskCorners(GuiGraphicsExtractor ctx, int left, int top, int right, int bottom, int radius, int color) {
      QuadBatch mine = openBatch(ctx);

      try {
         maskCornersShape(ctx, left, top, right, bottom, radius, color);
      } finally {
         closeBatch(ctx, mine);
      }
   }

   private static void maskCornersShape(GuiGraphicsExtractor ctx, int left, int top, int right, int bottom, int radius, int color) {
      if (ShapeStyle.smooth()) {
         SmoothShapes.mask(ctx, left, top, right, bottom, radius, color);
      } else {
         int r = Math.min(radius, Math.min(right - left, bottom - top) / 2);

         for (int i = 0; i < r; i++) {
            int cut = inset(r, i);
            if (cut != 0) {
               rect(ctx, left, top + i, left + cut, top + i + 1, color);
               rect(ctx, right - cut, top + i, right, top + i + 1, color);
               rect(ctx, left, bottom - 1 - i, left + cut, bottom - i, color);
               rect(ctx, right - cut, bottom - 1 - i, right, bottom - i, color);
            }
         }
      }
   }

   /** Rounded box with a left-to-right gradient (Pixel shape: vertical strips). */
   public static void fillRoundedH(GuiGraphicsExtractor ctx, int left, int top, int right, int bottom, int radius, int corners, int leftColor, int rightColor) {
      if (ShapeStyle.smooth()) {
         SmoothShapes.fillH(ctx, left, top, right, bottom, radius, corners, leftColor, rightColor);
         return;
      }
      int w = right - left;
      if (w <= 0) return;
      int r = Math.min(radius, Math.min(w, bottom - top) / 2);
      fillRounded(ctx, left, top, Math.min(right, left + Math.max(r, 1) * 2), bottom, radius, corners & 5, leftColor, leftColor);
      fillRounded(ctx, Math.max(left, right - Math.max(r, 1) * 2), top, right, bottom, radius, corners & 10, rightColor, rightColor);
      int from = left + Math.max(r, 1) * 2, to = right - Math.max(r, 1) * 2;
      if (to > from) {
         QuadBatch b = QuadBatch.colored(ctx);
         b.hgradient(from, top, to, bottom, lerp(leftColor, rightColor, (float)(from - left) / w), lerp(leftColor, rightColor, (float)(to - left) / w));
         b.submit(ctx);
      }
   }

   /** A procedural icon (see {@link Glyph}). */
   public static void glyph(GuiGraphicsExtractor ctx, Glyph glyph, float x, float y, float size, int color) {
      if (color >>> 24 == 0) return;
      SmoothShapes.glyph(ctx, glyph, x, y, size, color);
   }

   /** Soft shadow under a box, see {@link SoftShadows}. */
   public static void shadow(GuiGraphicsExtractor ctx, int left, int top, int right, int bottom, float radius, float sigma, int color, float dy) {
      SoftShadows.shadow(ctx, left, top, right, bottom, radius, sigma, color, dy, true);
   }

   public static void glow(GuiGraphicsExtractor ctx, int left, int top, int right, int bottom, float radius, float sigma, int color) {
      SoftShadows.glow(ctx, left, top, right, bottom, radius, sigma, color);
   }

   public static int inset(int radius, int row) {
      double dy = radius - row - 0.5;
      double dx = Math.sqrt(Math.max(0.0, radius * radius - dy * dy));
      return Math.max(0, (int)Math.ceil(radius - 0.5 - dx));
   }

   private static int rowInset(int radius, int row, int height) {
      if (radius <= 0) {
         return 0;
      } else if (row < radius) {
         return inset(radius, row);
      } else {
         return row >= height - radius ? inset(radius, height - 1 - row) : 0;
      }
   }

   private static int rowColor(int topColor, int bottomColor, int row, int height) {
      return topColor == bottomColor ? topColor : lerp(topColor, bottomColor, (row + 0.5F) / height);
   }

   private static QuadBatch openBatch(GuiGraphicsExtractor ctx) {
      if (open == null && !ShapeStyle.smooth()) {
         open = QuadBatch.colored(ctx);
         return open;
      } else {
         return null;
      }
   }

   private static void closeBatch(GuiGraphicsExtractor ctx, QuadBatch mine) {
      if (mine != null) {
         open = null;
         mine.submit(ctx);
      }
   }

   private static void rect(GuiGraphicsExtractor ctx, int x0, int y0, int x1, int y1, int color) {
      if (open != null) {
         open.fill(Math.min(x0, x1), Math.min(y0, y1), Math.max(x0, x1), Math.max(y0, y1), color);
      } else {
         ctx.fill(x0, y0, x1, y1, color);
      }
   }

   private static void grad(GuiGraphicsExtractor ctx, int x0, int y0, int x1, int y1, int topColor, int bottomColor) {
      if (open != null) {
         open.gradient(x0, y0, x1, y1, topColor, bottomColor);
      } else {
         ctx.fillGradient(x0, y0, x1, y1, topColor, bottomColor);
      }
   }

   public static int lerp(int from, int to, float t) {
      int out = 0;

      for (int shift = 0; shift < 32; shift += 8) {
         int a = from >>> shift & 0xFF;
         int b = to >>> shift & 0xFF;
         out |= Math.round(a + (b - a) * t) << shift;
      }

      return out;
   }
}
