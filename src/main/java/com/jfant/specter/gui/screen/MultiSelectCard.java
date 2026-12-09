package com.jfant.specter.gui.screen;

import com.jfant.specter.core.settings.StringSetting;
import com.jfant.specter.gui.theme.Pal;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Multi-select: one toggle chip per choice of a {@link StringSetting} with choices. The value stays a plain string of
 * the picked words separated by spaces, in choice order (old configs typed by hand, with commas, still read).
 */
final class MultiSelectCard extends Card {
   private static final Ui.Joiner COUNT = new Ui.Joiner();
   private static final int CHIP_H = 13;
   private static final int CHIP_GAP = 3;
   private final StringSetting setting;
   private final boolean[] picked;
   private final Object[] keys;
   private String parsed;

   MultiSelectCard(StringSetting setting) {
      super(setting.title, setting.description);
      this.setting = setting;
      this.picked = new boolean[setting.choices.length];
      this.keys = new Object[setting.choices.length];
      for (int i = 0; i < this.keys.length; i++) this.keys[i] = new Object();
   }

   private void parse() {
      String value = this.setting.get();
      if (value.equals(this.parsed)) return;
      this.parsed = value;
      java.util.Arrays.fill(this.picked, false);
      for (String word : value.toLowerCase(Locale.ROOT).split("[\s,;]+")) {
         for (int i = 0; i < this.setting.choices.length; i++) {
            if (this.setting.choices[i].toLowerCase(Locale.ROOT).equals(word)) this.picked[i] = true;
         }
      }
   }

   private int chipW(int i) {
      return Math.max(CHIP_H + 2, Ui.width(this.setting.choices[i]) + 10);
   }

   /** Rows of chips at a width (label on its own line above). */
   private int chipRows(int width) {
      int rows = 1;
      int x = 0;
      for (int i = 0; i < this.setting.choices.length; i++) {
         int w = this.chipW(i);
         if (x > 0 && x + w > width) {
            rows++;
            x = 0;
         }
         x += w + CHIP_GAP;
      }
      return rows;
   }

   @Override
   int height() {
      return this.heightFor(300);
   }

   @Override
   int heightFor(int width) {
      return 16 + this.chipRows(width - 12) * (CHIP_H + CHIP_GAP) + 2;
   }

   @Override
   void content(GuiGraphicsExtractor ctx, int mx, int my, boolean hover) {
      this.parse();
      int count = 0;
      for (boolean b : this.picked) if (b) count++;
      Ui.text(ctx, Ui.fit(this.label, this.w - 50), this.x + 6, this.y + 4, Pal.text);
      Ui.textRight(ctx, count == 0 ? "none" : COUNT.join(this, Ui.number(count), " picked", "", ""), this.x + this.w - 6, this.y + 4, count == 0 ? Pal.textMuted : Pal.textDim);
      int cx = this.x + 6;
      int cy = this.y + 16;
      for (int i = 0; i < this.setting.choices.length; i++) {
         int w = this.chipW(i);
         if (cx > this.x + 6 && cx + w > this.x + this.w - 6) {
            cx = this.x + 6;
            cy += CHIP_H + CHIP_GAP;
         }
         boolean over = Ui.in(mx, my, cx, cy, w, CHIP_H);
         Ui.chip(ctx, this.key(i), this.setting.choices[i], cx, cy, w, CHIP_H, this.picked[i], over);
         cx += w + CHIP_GAP;
      }
   }

   private Object key(int i) {
      return this.keys[i];
   }

   @Override
   void click(int mx, int my, int button, boolean shift) {
      this.parse();
      int cx = this.x + 6;
      int cy = this.y + 16;
      for (int i = 0; i < this.setting.choices.length; i++) {
         int w = this.chipW(i);
         if (cx > this.x + 6 && cx + w > this.x + this.w - 6) {
            cx = this.x + 6;
            cy += CHIP_H + CHIP_GAP;
         }
         if (Ui.in(mx, my, cx, cy, w, CHIP_H)) {
            this.picked[i] = !this.picked[i];
            StringBuilder sb = new StringBuilder();
            for (int j = 0; j < this.picked.length; j++) {
               if (this.picked[j]) {
                  if (!sb.isEmpty()) sb.append(' ');
                  sb.append(this.setting.choices[j]);
               }
            }
            this.setting.set(sb.toString());
            return;
         }
         cx += w + CHIP_GAP;
      }
   }

   @Override
   void reset() {
      this.setting.reset();
   }
}
