package com.jfant.specter.gui.screen;

import com.jfant.specter.gui.theme.Pal;
import com.mojang.blaze3d.platform.InputConstants;
import com.jfant.specter.anim.Animator;
import com.jfant.specter.anim.Channel;
import com.jfant.specter.anim.Motion;
import com.jfant.specter.anim.Spec;
import com.jfant.specter.core.SpecterCore;
import com.jfant.specter.core.systems.config.Config;
import com.jfant.specter.core.utils.render.color.Color;
import com.jfant.specter.render.CardText;
import com.jfant.specter.render.PurpleCard;
import com.jfant.specter.render.QuadBatch;
import com.jfant.specter.render.Glyph;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;

final class Ui {
   static final int TEXT_HEIGHT = 8;
   static String hint = "";
   static String tip = "";
   static Ui.Draggable dragging;
   private static Config config;

   private Ui() {
   }

   static boolean shiftDown() {
      long window = SpecterCore.mc.getWindow().handle();
      return InputConstants.isKeyDown(InputConstants.KEY_LSHIFT) || InputConstants.isKeyDown(InputConstants.KEY_RSHIFT);
   }

   static boolean in(int mx, int my, int x, int y, int w, int h) {
      return mx >= x && mx < x + w && my >= y && my < y + h;
   }

   static void text(GuiGraphicsExtractor ctx, String text, int x, int y, int color) {
      CardText.draw(ctx, text, (float)x, (float)y, color, true);
   }

   static int width(String text) {
      return CardText.width(text);
   }

   static int textY(int rowTop, int rowHeight) {
      return rowTop + (rowHeight - 8) / 2;
   }

   static void textRight(GuiGraphicsExtractor ctx, String text, int right, int y, int color) {
      text(ctx, text, right - width(text), y, color);
   }

   static void textCentered(GuiGraphicsExtractor ctx, String text, int centerX, int y, int color) {
      text(ctx, text, centerX - width(text) / 2, y, color);
   }

   static String fit(String text, int maxWidth) {
      return CardText.fit(text, maxWidth);
   }

   static List<String> wrap(String text, int maxWidth) {
      List<String> lines = new ArrayList<>();
      String line = "";

      for (String word : text.split(" ")) {
         String tried = line.isEmpty() ? word : line + " " + word;
         if (!line.isEmpty() && width(tried) > maxWidth) {
            lines.add(line);
            line = word;
         } else {
            line = tried;
         }
      }

      if (!line.isEmpty()) {
         lines.add(line);
      }

      return lines;
   }

   static Config config() {
      if (config == null) {
         config = Config.get();
      }

      return config;
   }

   private static boolean hoverEffects() {
      Config c = config();
      return c == null || c.hoverEffects.get();
   }

   static float hover(Object key, boolean over) {
      if (!hoverEffects()) {
         return over ? 1.0F : 0.0F;
      } else {
         return Animator.progress(key, "hover", over, Spec.HOVER, Spec.HOVER_OUT);
      }
   }

   static float hover(Object key, String part, boolean over) {
      if (!hoverEffects()) {
         return over ? 1.0F : 0.0F;
      } else {
         return Animator.progress(key, part, over, Spec.HOVER, Spec.HOVER_OUT);
      }
   }

   static void press(Object key) {
      if (hoverEffects()) {
         Animator.fire(key, "press", Spec.PRESS_HIT);
      }
   }

   static float pressed(Object key) {
      return Animator.pulse(key, "press");
   }

   static int alpha(int color, float factor) {
      return Math.round((color >>> 24) * Math.clamp(factor, 0.0F, 1.0F)) << 24 | color & 16777215;
   }

   static int mix(int from, int to, float t) {
      return t <= 0.0F ? from : (t >= 1.0F ? to : PurpleCard.lerp(from, to, t));
   }

   static void fill(GuiGraphicsExtractor ctx, int x0, int y0, int x1, int y1, int color) {
      int c = QuadBatch.faded(color);
      if (c >>> 24 != 0) {
         ctx.fill(x0, y0, x1, y1, c);
      }
   }

   static void box(GuiGraphicsExtractor ctx, int x, int y, int w, int h, boolean hover) {
      if (hover) {
         PurpleCard.fillRounded(ctx, x, y, x + w, y + h, 2, 15, Pal.cardHover, Pal.fade(Pal.cardHover, 0.65F));
      }
   }

   static void box(GuiGraphicsExtractor ctx, int x, int y, int w, int h, float lit) {
      if (lit > 0.01F) {
         PurpleCard.fillRounded(ctx, x, y, x + w, y + h, 2, 15, alpha(Pal.cardHover, lit), alpha(Pal.fade(Pal.cardHover, 0.65F), lit));
      }
   }

   static void glow(GuiGraphicsExtractor ctx, int x, int y, int w, int h) {
      glow(ctx, x, y, w, h, 1.0F);
   }

   static void glow(GuiGraphicsExtractor ctx, int x, int y, int w, int h, float lit) {
      if (!(lit <= 0.01F)) {
         PurpleCard.fillRounded(ctx, x - 1, y - 1, x + w + 1, y + h + 1, 4, 15, alpha(Pal.a(Pal.accent, 0x30), lit), alpha(Pal.a(Pal.accent, 0x30), lit));
         PurpleCard.fillRounded(ctx, x, y, x + w, y + h, 3, 15, alpha(Pal.a(Pal.accent, 0x78), lit), alpha(Pal.a(Pal.accent, 0x40), lit));
         PurpleCard.strokeRounded(ctx, x, y, x + w, y + h, 3, alpha(Pal.accent, lit), alpha(Pal.accent, lit));
      }
   }

   static void wash(GuiGraphicsExtractor ctx, int x, int y, int w, int h) {
      wash(ctx, x, y, w, h, 1.0F);
   }

   static void wash(GuiGraphicsExtractor ctx, int x, int y, int w, int h, float lit) {
      if (lit > 0.01F) {
         PurpleCard.fillRounded(ctx, x, y, x + w, y + h, 3, 15, alpha(Pal.wash, lit), alpha(Pal.fade(Pal.wash, 0.556F), lit));
      }
   }

   static void modulePill(GuiGraphicsExtractor ctx, int x, int y, int w, int h, boolean on) {
      if (on) {
         PurpleCard.fillRounded(ctx, x, y, x + w, y + h, h / 2, 15, Pal.accent, Pal.accentDeep);
         textCentered(ctx, "ON", x + w / 2, textY(y, h), Pal.accentText);
      } else {
         PurpleCard.fillRounded(ctx, x, y, x + w, y + h, h / 2, 15, Pal.trackOff, Pal.trackOff);
         PurpleCard.strokeRounded(ctx, x, y, x + w, y + h, h / 2, Pal.edge, Pal.edge);
         textCentered(ctx, "off", x + w / 2, textY(y, h), Pal.textDim);
      }
   }

   static void knobSwitch(GuiGraphicsExtractor ctx, int x, int y, boolean on) {
      toggle(ctx, null, x, y, on);
   }

   static void toggle(GuiGraphicsExtractor ctx, Object key, int x, int y, boolean on) {
      float t = on ? 1.0F : 0.0F;
      if (key != null) {
         t = Animator.progress(key, "switch", on, Spec.TOGGLE);
      }

      int w = 22;
      int h = 10;
      int track = PurpleCard.lerp(Pal.toggleOff, Pal.toggleOn, t);
      PurpleCard.fillRounded(ctx, x, y, x + w, y + h, 5, 15, track, PurpleCard.lerp(track, -16777216, 0.18F));
      float stretch = (float)(Math.sin(3.141592653589793 * t) * 3.0 * Math.min(1.0, Motion.amount(Channel.GUI)));
      float left = x + 2 + t * (w - 10) - (on ? stretch : 0.0F);
      float right = x + 2 + t * (w - 10) + 6.0F + (on ? 0.0F : stretch);
      int kl = Math.round(Math.max((float)(x + 2), left));
      int kr = Math.round(Math.min((float)(x + w - 2), right));
      PurpleCard.fillRounded(ctx, kl, y + 2, kr, y + h - 2, 3, 15, -1, -1513240);
   }

   static void arrow(GuiGraphicsExtractor ctx, int x, int y, float open, int color) {
      int down = alpha(color, open);
      int side = alpha(color, 1.0F - open);
      QuadBatch b = QuadBatch.colored(ctx);

      for (int i = 0; i < 4; i++) {
         if (down >>> 24 != 0) {
            b.fill(x + i, y + 1 + i, x + 7 - i, y + 2 + i, down);
         }

         if (side >>> 24 != 0) {
            b.fill(x + 1 + i, y + i, x + 2 + i, y + 7 - i, side);
         }
      }

      b.submit(ctx);
   }

   static void arrow(GuiGraphicsExtractor ctx, int x, int y, boolean open, int color) {
      arrow(ctx, x, y, open ? 1.0F : 0.0F, color);
   }

   static void button(GuiGraphicsExtractor ctx, String label, int x, int y, int w, int h, boolean hover) {
      button(ctx, label, label, x, y, w, h, hover);
   }

   static void button(GuiGraphicsExtractor ctx, Object key, String label, int x, int y, int w, int h, boolean hover) {
      float lit = hover(key, "button", hover);
      float down = pressed(key);
      int top = mix(Pal.buttonTop, Pal.buttonHover, lit);
      int bottom = mix(Pal.buttonBottom, Pal.buttonTop, lit);
      if (down > 0.01F) {
         top = mix(top, Pal.buttonPress, down * 0.7F);
         bottom = mix(bottom, Pal.buttonHover, down * 0.7F);
      }

      PurpleCard.fillRounded(ctx, x, y, x + w, y + h, 3, 15, top, bottom);
      int edge = mix(Pal.edge, Pal.accent, lit);
      PurpleCard.strokeRounded(ctx, x, y, x + w, y + h, 3, edge, edge);
      textCentered(ctx, label, x + w / 2, textY(y, h), mix(Pal.text, -1, lit));
   }

   // ---- cached strings for render paths ----------------------------------------------------------------------

   /**
    * a + b + c + d, cached per key: rebuilt only when one of the parts is a different String object. For hover hints
    * and labels drawn every frame (no string building per frame). One Joiner per call site.
    */
   static final class Joiner {
      private final java.util.Map<Object, String[]> cache = new java.util.IdentityHashMap<>();

      String join(Object key, String a, String b, String c, String d) {
         String[] e = this.cache.get(key);
         if (e == null) {
            if (this.cache.size() > 2048) this.cache.clear();
            e = new String[5];
            this.cache.put(key, e);
         } else if (e[0] == a && e[1] == b && e[2] == c && e[3] == d) {
            return e[4];
         }

         e[0] = a;
         e[1] = b;
         e[2] = c;
         e[3] = d;
         e[4] = a + b + c + d;
         return e[4];
      }
   }

   private static final java.util.Map<String, String> UPPER = new java.util.HashMap<>();

   /** Upper-case text, cached (section headers draw it every frame). */
   static String upper(String s) {
      String u = UPPER.get(s);
      if (u == null) {
         if (UPPER.size() > 1024) UPPER.clear();
         u = s.toUpperCase(java.util.Locale.ROOT);
         UPPER.put(s, u);
      }

      return u;
   }

   private static final String[] NUMBERS = new String[1000];

   /** Small non-negative numbers as strings without allocating each frame. */
   static String number(int n) {
      if (n < 0 || n >= NUMBERS.length) return String.valueOf(n);
      String s = NUMBERS[n];
      if (s == null) s = NUMBERS[n] = String.valueOf(n);
      return s;
   }

   // ---- new primitives (Sheet, Themes, Window layout) ------------------------------------------------------------

   /** A procedural icon, see {@link Glyph}. */
   static void glyph(GuiGraphicsExtractor ctx, Glyph glyph, float x, float y, float size, int color) {
      PurpleCard.glyph(ctx, glyph, x, y, size, color);
   }

   /** The big switch in sheet and card headers (30 x 14). Green on, red off, in every theme. */
   static void bigSwitch(GuiGraphicsExtractor ctx, Object key, int x, int y, boolean on) {
      float t = key == null ? (on ? 1.0F : 0.0F) : Animator.progress(key, "big-switch", on, Spec.TOGGLE);
      int w = 30;
      int h = 14;
      int track = PurpleCard.lerp(Pal.toggleOff, Pal.toggleOn, t);
      PurpleCard.fillRounded(ctx, x, y, x + w, y + h, h / 2, 15, track, PurpleCard.lerp(track, 0xFF000000, 0.18F));
      float stretch = (float)(Math.sin(Math.PI * t) * 4.0 * Math.min(1.0, Motion.amount(Channel.GUI)));
      float left = x + 2 + t * (w - 14) - (on ? stretch : 0.0F);
      float right = x + 2 + t * (w - 14) + 10.0F + (on ? 0.0F : stretch);
      int kl = Math.round(Math.max((float)(x + 2), left));
      int kr = Math.round(Math.min((float)(x + w - 2), right));
      PurpleCard.fillRounded(ctx, kl, y + 2, kr, y + h - 2, 5, 15, 0xFFFFFFFF, 0xFFE8E8E8);
   }

   static int chipWidth(String label) {
      return width(label) + 12;
   }

   /** A pill label: section chips, tabs, filters. */
   static void chip(GuiGraphicsExtractor ctx, Object key, String label, int x, int y, int w, int h, boolean selected, boolean hover) {
      float lit = hover(key, "chip", hover);
      float sel = Animator.progress(key, "chip-sel", selected, Spec.TINT);
      int fill = mix(mix(Pal.card, Pal.cardHover, lit), Pal.cardActive, sel);
      PurpleCard.fillRounded(ctx, x, y, x + w, y + h, h / 2, 15, fill, fill);
      if (sel > 0.01F) {
         int edge = alpha(Pal.accent, sel);
         PurpleCard.strokeRounded(ctx, x, y, x + w, y + h, h / 2, edge, edge);
      }

      textCentered(ctx, fit(label, w - 6), x + w / 2, textY(y, h), mix(mix(Pal.textDim, Pal.text, lit), Pal.textStrong, sel));
   }

   /**
    * Segmented control: labels side by side in a track, the selected one on an accent pill that glides between them.
    * Returns nothing; use {@link #segmentAt} to hit-test.
    */
   static void segmented(GuiGraphicsExtractor ctx, Object key, Object[] labels, int selected, int x, int y, int w, int h, int mx, int my) {
      PurpleCard.fillRounded(ctx, x, y, x + w, y + h, Math.min(h / 2, PurpleCard.radiusSmall() + 2), 15, Pal.inset, Pal.inset);
      PurpleCard.strokeRounded(ctx, x, y, x + w, y + h, Math.min(h / 2, PurpleCard.radiusSmall() + 2), Pal.fade(Pal.edge, 0.6F), Pal.fade(Pal.edge, 0.6F));
      int n = Math.max(1, labels.length);
      float seg = (float)(w - 2) / n;
      float at = Animator.follow(key, "seg", selected, 0.09, Channel.GUI);
      int px = Math.round(x + 1 + at * seg);
      PurpleCard.fillRounded(ctx, px, y + 1, Math.round(px + seg), y + h - 1, Math.min((h - 2) / 2, PurpleCard.radiusSmall() + 1), 15, Pal.accent, Pal.accentDeep);

      for (int i = 0; i < n; i++) {
         int sx = Math.round(x + 1 + i * seg);
         int ex = Math.round(x + 1 + (i + 1) * seg);
         boolean over = in(mx, my, sx, y, ex - sx, h);
         float near = 1.0F - Math.min(1.0F, Math.abs(at - i));
         int color = mix(over ? Pal.text : Pal.textDim, Pal.accentText, near);
         textCentered(ctx, fit(String.valueOf(labels[i]), ex - sx - 4), (sx + ex) / 2, textY(y, h), color);
      }
   }

   static int segmentAt(int count, int x, int w, int mx) {
      if (count <= 0) return -1;
      float seg = (float)(w - 2) / count;
      int i = (int)((mx - x - 1) / seg);
      return Math.max(0, Math.min(count - 1, i));
   }

   /** A value pill with a chevron: opens a dropdown. */
   static void dropdownPill(GuiGraphicsExtractor ctx, Object key, String value, int x, int y, int w, int h, boolean hover, boolean open) {
      float lit = Math.max(hover(key, "pill", hover), open ? 1.0F : 0.0F);
      PurpleCard.fillRounded(ctx, x, y, x + w, y + h, PurpleCard.radiusSmall(), 15, Pal.field, Pal.field);
      int edge = mix(Pal.edge, Pal.accent, lit);
      PurpleCard.strokeRounded(ctx, x, y, x + w, y + h, PurpleCard.radiusSmall(), edge, edge);
      text(ctx, fit(value, w - 18), x + 5, textY(y, h), mix(Pal.text, Pal.textStrong, lit));
      glyph(ctx, open ? Glyph.CHEVRON_UP : Glyph.CHEVRON_DOWN, x + w - 12, y + (h - 8) / 2.0F, 8, mix(Pal.textDim, Pal.accent, lit));
   }

   /** An icon button (glyph in a soft round hover). */
   static boolean iconButton(GuiGraphicsExtractor ctx, Object key, Glyph glyph, int x, int y, int size, int mx, int my, int color) {
      boolean over = in(mx, my, x, y, size, size);
      float lit = hover(key, glyph.name(), over);
      if (lit > 0.01F) {
         PurpleCard.fillRounded(ctx, x, y, x + size, y + size, size / 2, 15, alpha(Pal.cardHover, lit * 1.5F), alpha(Pal.cardHover, lit * 1.5F));
      }

      float g = size * 0.62F;
      glyph(ctx, glyph, x + (size - g) / 2.0F, y + (size - g) / 2.0F, g, mix(color, Pal.accent, lit));
      return over;
   }

   /** Focus ring: a hairline accent stroke with a soft glow. */
   static void focusRing(GuiGraphicsExtractor ctx, int x, int y, int w, int h, float lit) {
      if (lit <= 0.01F) return;
      PurpleCard.fillRounded(ctx, x - 1, y - 1, x + w + 1, y + h + 1, PurpleCard.radiusSmall() + 1, 15, alpha(Pal.glow, lit * 0.5F), alpha(Pal.glow, lit * 0.5F));
      PurpleCard.strokeRounded(ctx, x, y, x + w, y + h, PurpleCard.radiusSmall(), alpha(Pal.accent, lit), alpha(Pal.accent, lit));
   }

   /** Value text in a small inset chip, right-aligned at {@code right}. Returns the chip's left edge. */
   static int valueChip(GuiGraphicsExtractor ctx, String text, int right, int y, int h, int color, boolean lit) {
      int w = width(text) + 8;
      int left = right - w;
      PurpleCard.fillRounded(ctx, left, y, right, y + h, PurpleCard.radiusSmall(), 15, lit ? Pal.a(Pal.accent, 0x30) : Pal.inset, lit ? Pal.a(Pal.accent, 0x30) : Pal.inset);
      text(ctx, text, left + 4, textY(y, h), color);
      return left;
   }

   /** An item's stack for an icon, or EMPTY while item components are not bound (GUI open during a resource reload). */
   static ItemStack stack(net.minecraft.world.item.Item item) {
      try {
         return item == null ? ItemStack.EMPTY : item.getDefaultInstance();
      } catch (RuntimeException notReady) {
         return ItemStack.EMPTY;
      }
   }

   static void item(GuiGraphicsExtractor ctx, ItemStack stack, int x, int y) {
      ctx.item(stack, x, y);
   }

   static int argb(Color c) {
      return (c.a & 0xFF) << 24 | (c.r & 0xFF) << 16 | (c.g & 0xFF) << 8 | c.b & 0xFF;
   }

   static int[] hsv(float h, float s, float v) {
      float hh = (h - (float)Math.floor(h)) * 6.0F;
      int sector = (int)hh;
      float f = hh - sector;
      float p = v * (1.0F - s);
      float q = v * (1.0F - s * f);
      float t = v * (1.0F - s * (1.0F - f));
      float r;
      float g;
      float b;
      switch (sector) {
         case 0:
            r = v;
            g = t;
            b = p;
            break;
         case 1:
            r = q;
            g = v;
            b = p;
            break;
         case 2:
            r = p;
            g = v;
            b = t;
            break;
         case 3:
            r = p;
            g = q;
            b = v;
            break;
         case 4:
            r = t;
            g = p;
            b = v;
            break;
         default:
            r = v;
            g = p;
            b = q;
      }

      return new int[]{Math.round(r * 255.0F), Math.round(g * 255.0F), Math.round(b * 255.0F)};
   }

   static float[] toHsv(int r, int g, int b) {
      float rf = r / 255.0F;
      float gf = g / 255.0F;
      float bf = b / 255.0F;
      float max = Math.max(rf, Math.max(gf, bf));
      float min = Math.min(rf, Math.min(gf, bf));
      float d = max - min;
      float h;
      if (d == 0.0F) {
         h = 0.0F;
      } else if (max == rf) {
         h = (gf - bf) / d % 6.0F / 6.0F;
      } else if (max == gf) {
         h = ((bf - rf) / d + 2.0F) / 6.0F;
      } else {
         h = ((rf - gf) / d + 4.0F) / 6.0F;
      }

      if (h < 0.0F) {
         h++;
      }

      return new float[]{h, max == 0.0F ? 0.0F : d / max, max};
   }

   interface Draggable {
      void drag(int var1, int var2);

      void release();
   }
}
