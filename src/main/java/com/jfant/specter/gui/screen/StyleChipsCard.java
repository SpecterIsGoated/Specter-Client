package com.jfant.specter.gui.screen;

import com.jfant.specter.gui.theme.Pal;
import com.jfant.specter.gui.theme.Param;
import com.jfant.specter.render.CardSpot;
import com.jfant.specter.render.HudCards;
import com.jfant.specter.render.PurpleCard;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** A row of tiny live samples, one per HUD card style. Click picks the card's style ("Theme" follows the theme). */
final class StyleChipsCard extends Card {
   private static final HudCards.CardStyle[] STYLES = HudCards.CardStyle.values();
   private static final int CHIP_W = 44;
   private static final String[] NOW = labels("Now: ", "");
   private static final String[] HINTS = labels("", " style for this card.");

   private static String[] labels(String before, String after) {
      Param.HudStyle[] all = Param.HudStyle.values();
      String[] out = new String[all.length];
      for (int i = 0; i < all.length; i++) out[i] = before + all[i].name() + after;
      return out;
   }
   private static final int CHIP_H = 30;
   private final CardSpot spot;

   StyleChipsCard(CardSpot spot) {
      super("Card style", "How this card is drawn. Theme follows the theme's HUD style; the others fix this card's look.");
      this.spot = spot;
   }

   private int cols(int width) {
      return Math.max(1, (width - 8 + 4) / (CHIP_W + 4));
   }

   @Override
   int height() {
      return this.heightFor(300);
   }

   @Override
   int heightFor(int width) {
      int rows = (STYLES.length + this.cols(width) - 1) / this.cols(width);
      return 16 + rows * (CHIP_H + 4) + 2;
   }

   @Override
   void content(GuiGraphicsExtractor ctx, int mx, int my, boolean hover) {
      Ui.text(ctx, this.label, this.x + 6, this.y + 4, Pal.text);
      Param.HudStyle shown = HudCards.style(this.spot);
      Ui.textRight(ctx, NOW[shown.ordinal()], this.x + this.w - 6, this.y + 4, Pal.textDim);
      int cols = this.cols(this.w);
      for (int i = 0; i < STYLES.length; i++) {
         int cx = this.x + 4 + i % cols * (CHIP_W + 4);
         int cy = this.y + 16 + i / cols * (CHIP_H + 4);
         HudCards.CardStyle style = STYLES[i];
         boolean picked = this.spot.cardStyle() == style;
         boolean over = Ui.in(mx, my, cx, cy, CHIP_W, CHIP_H);
         float lit = Ui.hover(style, "style-chip", over);
         int back = Ui.mix(Pal.inset, Pal.cardHover, lit);
         PurpleCard.fillRounded(ctx, cx, cy, cx + CHIP_W, cy + CHIP_H, PurpleCard.radiusSmall(), 15, back, back);
         Param.HudStyle sample = style == HudCards.CardStyle.Theme ? (Pal.hudStyle == Param.HudStyle.Auto ? shown : Pal.hudStyle) : Param.HudStyle.valueOf(style.name());
         HudCards.draw(ctx, sample, HudCards.opacity(this.spot), cx + 5, cy + 4, cx + CHIP_W - 5, cy + 18, Pal.accent, Pal.accent2);
         Ui.fill(ctx, cx + 9, cy + 9, cx + 9 + 18, cy + 10, Pal.hudText);
         Ui.fill(ctx, cx + 9, cy + 12, cx + 9 + 12, cy + 13, Pal.hudDim);
         Ui.textCentered(ctx, Ui.fit(style.name(), CHIP_W - 4), cx + CHIP_W / 2, cy + 20, picked ? Pal.textStrong : Pal.textDim);
         int edge = picked ? Pal.accent : Ui.alpha(Pal.edge, 0.5F + 0.5F * lit);
         PurpleCard.strokeRounded(ctx, cx, cy, cx + CHIP_W, cy + CHIP_H, PurpleCard.radiusSmall(), edge, edge);
         if (over) Ui.hint = style == HudCards.CardStyle.Theme ? "Theme: follow Themes > HUD style." : HINTS[Param.HudStyle.valueOf(style.name()).ordinal()];
      }
   }

   @Override
   void click(int mx, int my, int button, boolean shift) {
      int cols = this.cols(this.w);
      for (int i = 0; i < STYLES.length; i++) {
         int cx = this.x + 4 + i % cols * (CHIP_W + 4);
         int cy = this.y + 16 + i / cols * (CHIP_H + 4);
         if (Ui.in(mx, my, cx, cy, CHIP_W, CHIP_H)) {
            this.spot.cardStyle(STYLES[i]);
            return;
         }
      }
   }

   @Override
   void reset() {
      this.spot.cardStyle(HudCards.CardStyle.Theme);
   }
}
