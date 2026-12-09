package com.jfant.specter.gui.screen;

import com.jfant.specter.core.settings.Setting;
import com.jfant.specter.gui.theme.Pal;
import java.util.function.BooleanSupplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;

abstract class Card {
   private static final Ui.Joiner CHANGED_HINT = new Ui.Joiner();
   final String label;
   final String description;
   int x;
   int y;
   int w;
   int h;
   /** The setting behind this card, if any (filter, search reveal). */
   Setting<?> setting;
   /** True when the value differs from its default: shows the modified dot. */
   BooleanSupplier modified;

   Card(String label, String description) {
      this.label = label;
      this.description = description == null ? "" : description;
   }

   boolean compact() {
      return false;
   }

   int minWidth() {
      return 0;
   }

   abstract int height();

   /** Height at a given width; cards whose height follows their width (grids) override this. */
   int heightFor(int width) {
      return this.height();
   }

   /** Changes whenever this card's layout would (number of tiles in a grid). */
   int layoutStamp() {
      return 0;
   }

   /** False for cards that draw their own background (theme grid). */
   boolean boxed() {
      return true;
   }

   final void render(GuiGraphicsExtractor ctx, int mx, int my) {
      boolean hover = Ui.in(mx, my, this.x, this.y, this.w, this.h);
      if (hover) {
         Ui.hint = this.description.isEmpty() ? this.label : this.description;
      }

      if (this.boxed()) Ui.box(ctx, this.x, this.y, this.w, this.h, Ui.hover(this, hover));
      float down = this.boxed() ? Ui.pressed(this) : 0.0F;
      if (down > 0.01F) {
         Ui.box(ctx, this.x, this.y, this.w, this.h, down * 1.4F);
      }

      float flash = com.jfant.specter.anim.Animator.pulse(this, "reset");
      if (flash > 0.01F) {
         Ui.glow(ctx, this.x, this.y, this.w, this.h, flash * 0.8F);
      }

      float found = com.jfant.specter.anim.Animator.pulse(this, "pulse");
      if (found > 0.01F) {
         Ui.glow(ctx, this.x, this.y, this.w, this.h, found);
      }

      if (this.modified != null && this.modified.getAsBoolean()) {
         Ui.fill(ctx, this.x + 1, this.y + this.h / 2 - 3, this.x + 3, this.y + this.h / 2 + 3, Pal.accent);
         if (hover && this.description.isEmpty()) {
            Ui.hint = CHANGED_HINT.join(this, this.label, " (changed - right-click to reset)", "", "");
         }
      }

      this.content(ctx, mx, my, hover);
   }

   abstract void content(GuiGraphicsExtractor var1, int var2, int var3, boolean var4);

   abstract void click(int var1, int var2, int var3, boolean var4);

   void reset() {
   }

   boolean contains(int mx, int my) {
      return Ui.in(mx, my, this.x, this.y, this.w, this.h);
   }
}
