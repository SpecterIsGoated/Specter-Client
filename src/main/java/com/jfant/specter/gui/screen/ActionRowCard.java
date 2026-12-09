package com.jfant.specter.gui.screen;

import com.jfant.specter.gui.theme.Pal;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** A name with small buttons on the right (a friend: Remove; a profile: Save, Load, Delete). Danger buttons ask twice. */
final class ActionRowCard extends Card {
   private final String sub;
   private final List<Action> actions;
   private Action armed;
   private long armedAt;

   record Action(String label, boolean danger, Runnable run) {
   }

   ActionRowCard(String label, String sub, String description, List<Action> actions) {
      super(label, description);
      this.sub = sub;
      this.actions = actions;
   }

   @Override
   int height() {
      return 20;
   }

   private int buttonWidth(Action a) {
      return Ui.width(this.isArmed(a) ? "Sure?" : a.label()) + 12;
   }

   private boolean isArmed(Action a) {
      return this.armed == a && System.currentTimeMillis() - this.armedAt < 3000L;
   }

   @Override
   void content(GuiGraphicsExtractor ctx, int mx, int my, boolean hover) {
      int bx = this.x + this.w - 3;
      for (int i = this.actions.size() - 1; i >= 0; i--) {
         Action a = this.actions.get(i);
         int bw = this.buttonWidth(a);
         bx -= bw;
         boolean over = Ui.in(mx, my, bx, this.y + 3, bw, 14);
         Ui.button(ctx, a, this.isArmed(a) ? "Sure?" : a.label(), bx, this.y + 3, bw, 14, over);
         if (a.danger() && (over || this.isArmed(a))) {
            Ui.textCentered(ctx, this.isArmed(a) ? "Sure?" : a.label(), bx + bw / 2, Ui.textY(this.y + 3, 14), Pal.danger);
         }
         bx -= 3;
      }

      int textRoom = bx - this.x - 8;
      Ui.text(ctx, Ui.fit(this.label, textRoom), this.x + 6, Ui.textY(this.y, this.h), Pal.text);
      if (this.sub != null && !this.sub.isEmpty()) {
         int lw = Ui.width(Ui.fit(this.label, textRoom));
         Ui.text(ctx, Ui.fit(this.sub, Math.max(0, textRoom - lw - 6)), this.x + 12 + lw, Ui.textY(this.y, this.h), Pal.textDim);
      }
   }

   @Override
   void click(int mx, int my, int button, boolean shift) {
      int bx = this.x + this.w - 3;
      for (int i = this.actions.size() - 1; i >= 0; i--) {
         Action a = this.actions.get(i);
         int bw = this.buttonWidth(a);
         bx -= bw;
         if (Ui.in(mx, my, bx, this.y + 3, bw, 14)) {
            Ui.press(a);
            if (a.danger() && !this.isArmed(a)) {
               this.armed = a;
               this.armedAt = System.currentTimeMillis();
            } else {
               this.armed = null;
               a.run().run();
            }
            return;
         }
         bx -= 3;
      }
   }
}
