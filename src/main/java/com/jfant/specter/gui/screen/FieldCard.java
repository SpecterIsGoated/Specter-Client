package com.jfant.specter.gui.screen;

import com.jfant.specter.gui.theme.Pal;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** A text field with an action button ("Add a friend", "New profile"). Enter does the same as the button. */
final class FieldCard extends Card {
   private final TextField field;
   private final String button;
   private final Consumer<String> action;

   FieldCard(String placeholder, String button, String description, Consumer<String> action) {
      super(placeholder, description);
      this.field = new TextField(placeholder);
      this.button = button;
      this.action = action;
      this.field.onEnter = this::run;
   }

   private void run() {
      String text = this.field.text.trim();
      if (!text.isEmpty()) {
         this.action.accept(text);
      }
   }

   void clear() {
      this.field.setText("");
   }

   @Override
   int height() {
      return 22;
   }

   @Override
   void content(GuiGraphicsExtractor ctx, int mx, int my, boolean hover) {
      int bw = Ui.width(this.button) + 14;
      this.field.render(ctx, this.x + 4, this.y + 4, this.w - bw - 12, 14);
      int bx = this.x + this.w - bw - 4;
      Ui.button(ctx, this, this.button, bx, this.y + 4, bw, 14, Ui.in(mx, my, bx, this.y + 4, bw, 14));
   }

   @Override
   void click(int mx, int my, int button, boolean shift) {
      if (this.field.click(mx, my)) return;
      int bw = Ui.width(this.button) + 14;
      if (Ui.in(mx, my, this.x + this.w - bw - 4, this.y + 4, bw, 14)) {
         Ui.press(this);
         this.run();
      }
   }

}
