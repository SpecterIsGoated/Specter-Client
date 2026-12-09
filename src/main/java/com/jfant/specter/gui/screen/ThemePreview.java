package com.jfant.specter.gui.screen;

import com.jfant.specter.gui.theme.Pal;
import com.jfant.specter.gui.theme.Palette;
import com.jfant.specter.render.PurpleCard;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** A tiny live click GUI drawn in another theme's palette: bar with the logo, two module rows, a slider. */
final class ThemePreview {
   static final int HEIGHT = 58;

   private ThemePreview() {
   }

   /** Draws the preview into a rect. {@code key} keeps the rows' animation state apart per theme. */
   static void draw(GuiGraphicsExtractor ctx, Object key, Palette palette, int x, int y, int w, int h) {
      Pal.push(palette);
      try {
         // world behind the window: the backdrop over a neutral grey, so glass themes read right
         PurpleCard.fillRounded(ctx, x, y, x + w, y + h, PurpleCard.radiusSmall(), 15, 0xFF3A4048, 0xFF23272D);
         PurpleCard.fillRounded(ctx, x, y, x + w, y + h, PurpleCard.radiusSmall(), 15, Pal.backdrop, Pal.backdrop);
         int px = x + 5;
         int py = y + 5;
         int pw = w - 10;
         PurpleCard.bubble(ctx, px, py, px + pw, py + 13);
         Ui.text(ctx, "SPECTER", px + 5, Ui.textY(py, 13), Pal.accent);
         int bw = Math.min(34, pw / 4);
         PurpleCard.fillRounded(ctx, px + pw - bw - 3, py + 3, px + pw - 3, py + 10, 3, 15, Pal.buttonTop, Pal.buttonBottom);
         int cy = py + 16;
         int ch = h - (cy - y) - 5;
         PurpleCard.card(ctx, px, cy, px + pw, cy + ch);
         int rowW = pw - 6;
         int rx = px + 3;
         int ry = cy + 3;
         Ui.wash(ctx, rx, ry, rowW, 11, 0.8F);
         Ui.text(ctx, Ui.fit("Sus Chunks", rowW - 30), rx + 4, Ui.textY(ry, 11), Pal.textStrong);
         Ui.toggle(ctx, null, rx + rowW - 25, ry + 1, true);
         ry += 12;
         if (ry + 11 <= cy + ch - 2) {
            Ui.text(ctx, Ui.fit("Player ESP", rowW - 30), rx + 4, Ui.textY(ry, 11), Pal.text);
            Ui.toggle(ctx, null, rx + rowW - 25, ry + 1, false);
            ry += 12;
         }

         if (ry + 4 <= cy + ch - 1) {
            int sl = rx + 4;
            int sr = rx + rowW - 18;
            int sy = ry + 1;
            PurpleCard.fillRounded(ctx, sl, sy, sr, sy + 3, 1, 15, Pal.sliderTrack, Pal.sliderTrack2);
            int at = sl + (sr - sl) * 3 / 5;
            PurpleCard.fillRoundedH(ctx, sl, sy, at, sy + 3, 1, 15, Pal.accent2, Pal.accent);
            PurpleCard.fillRounded(ctx, at - 2, sy - 1, at + 2, sy + 4, 2, 15, Pal.knob, Pal.knob);
            Ui.textRight(ctx, "12", rx + rowW - 2, sy - 2, Pal.textDim);
         }
      } finally {
         Pal.pop();
      }
   }
}
