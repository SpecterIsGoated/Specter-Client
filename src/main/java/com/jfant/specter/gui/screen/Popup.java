package com.jfant.specter.gui.screen;

import com.mojang.blaze3d.platform.InputConstants;
import com.jfant.specter.anim.Channel;
import com.jfant.specter.anim.Motion;
import com.jfant.specter.anim.Spec;
import com.jfant.specter.anim.Tween;
import com.jfant.specter.gui.theme.Pal;
import com.jfant.specter.render.Glyph;
import com.jfant.specter.render.PurpleCard;
import com.jfant.specter.render.QuadBatch;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * The one floating layer above everything in Specter's screens: dropdown lists, the "..." menu, the colour popover.
 * Anchored to a rectangle, opens below it (above when there is no room), fades and slides a little. Only one at a time.
 */
abstract class Popup {
   private static Popup current;
   private static int viewW = 640;
   private static int viewH = 360;
   int x;
   int y;
   int w;
   int h;
   private final Tween presence = Tween.progress(Spec.POP_IN, false);
   private boolean closing;
   private boolean above;
   final Object owner;

   Popup(Object owner) {
      this.owner = owner;
      this.presence.set(0.0).to(1.0, Spec.POP_IN);
   }

   static Popup current() {
      return current != null && !current.closing ? current : null;
   }

   static boolean showing(Object owner) {
      Popup p = current();
      return p != null && p.owner == owner;
   }

   static void open(Popup popup) {
      if (current != null && current != popup) Focus.clear();
      current = popup;
   }

   static void close() {
      if (current != null && !current.closing) {
         current.closing = true;
         current.presence.to(0.0, Spec.POP_OUT);
         current.onClose();
      }
   }

   static void clearNow() {
      current = null;
   }

   void onClose() {
   }

   /** Places the popup at an anchor rect, flipping above when it does not fit below. */
   Popup anchor(int ax, int ay, int aw, int ah, int width, int height) {
      this.w = width;
      this.h = Math.min(height, viewH - 8);
      this.x = Math.max(4, Math.min(ax, viewW - 4 - width));
      int below = ay + ah + 2;
      this.above = below + this.h > viewH - 4 && ay - 2 - this.h >= 4;
      this.y = this.above ? ay - 2 - this.h : Math.max(4, Math.min(below, viewH - 4 - this.h));
      return this;
   }

   static void renderLayer(GuiGraphicsExtractor ctx, int vw, int vh, int mx, int my) {
      viewW = vw;
      viewH = vh;
      Popup p = current;
      if (p == null) return;
      float k = p.presence.getF();
      if (p.closing && p.presence.done()) {
         current = null;
         return;
      }

      float travel = (float)Motion.amount(Channel.GUI);
      ctx.pose().pushMatrix();
      ctx.pose().translate(0.0F, (1.0F - k) * 4.0F * travel * (p.above ? 1 : -1));
      QuadBatch.pushAlpha(k);
      try {
         PurpleCard.shadow(ctx, p.x, p.y, p.x + p.w, p.y + p.h, PurpleCard.radius(), 6.0F, Pal.a(0xFF000000, 0x60), 2.0F);
         PurpleCard.bubble(ctx, p.x, p.y, p.x + p.w, p.y + p.h);
         boolean live = !p.closing && Ui.in(mx, my, p.x, p.y, p.w, p.h);
         p.render(ctx, live ? mx : -9999, live ? my : -9999);
      } finally {
         QuadBatch.popAlpha();
         ctx.pose().popMatrix();
      }
   }

   /** Mouse press: true if the popup took it. Outside closes it (and still swallows the click). */
   static boolean mouse(int mx, int my, int button) {
      Popup p = current();
      if (p == null) return false;
      if (Ui.in(mx, my, p.x, p.y, p.w, p.h)) {
         p.click(mx, my, button);
      } else {
         close();
      }

      return true;
   }

   static boolean scroll(int mx, int my, double amount) {
      Popup p = current();
      if (p == null) return false;
      if (Ui.in(mx, my, p.x, p.y, p.w, p.h)) p.scrolled(amount);
      return true;
   }

   static boolean keyPressed(int key) {
      Popup p = current();
      if (p == null) return false;
      if (key == InputConstants.KEY_ESCAPE) {
         close();
         return true;
      }

      return p.key(key);
   }

   abstract void render(GuiGraphicsExtractor ctx, int mx, int my);

   abstract void click(int mx, int my, int button);

   void scrolled(double amount) {
   }

   boolean key(int key) {
      return false;
   }

   // ---- a list of choices -------------------------------------------------------------------------------------

   static final class Menu extends Popup {
      private static final int ROW = 14;
      private final List<Item> items = new ArrayList<>();
      private final Scroll scroll = new Scroll();
      private int keyed = -1;

      Menu(Object owner) {
         super(owner);
      }

      Menu add(String label, Runnable run) {
         this.items.add(new Item(label, null, run, null, false));
         return this;
      }

      Menu add(String label, Glyph glyph, Runnable run) {
         this.items.add(new Item(label, glyph, run, null, false));
         return this;
      }

      Menu check(String label, BooleanSupplier checked, Runnable run) {
         this.items.add(new Item(label, null, run, checked, false));
         return this;
      }

      Menu danger(String label, Glyph glyph, Runnable run) {
         this.items.add(new Item(label, glyph, run, null, true));
         return this;
      }

      int widthNeeded() {
         int w = 60;
         for (Item i : this.items) w = Math.max(w, Ui.width(i.label) + 30);
         return w;
      }

      int heightNeeded() {
         return this.items.size() * ROW + 6;
      }

      /** Opens under the anchor. */
      Menu show(int ax, int ay, int aw, int ah) {
         this.anchor(ax, ay, aw, ah, Math.max(aw, this.widthNeeded()), this.heightNeeded());
         Popup.open(this);
         return this;
      }

      @Override
      void render(GuiGraphicsExtractor ctx, int mx, int my) {
         this.scroll.size(this.h - 6, this.items.size() * ROW);
         int top = this.y + 3 - this.scroll.offset();
         ctx.enableScissor(this.x, this.y + 2, this.x + this.w, this.y + this.h - 2);
         for (int i = 0; i < this.items.size(); i++) {
            Item item = this.items.get(i);
            int ry = top + i * ROW;
            boolean over = Ui.in(mx, my, this.x + 3, ry, this.w - 6, ROW) || i == this.keyed;
            Ui.wash(ctx, this.x + 3, ry, this.w - 6, ROW, Ui.hover(item, over));
            int color = item.danger ? Pal.danger : (over ? Pal.textStrong : Pal.text);
            int tx = this.x + 8;
            if (item.checked != null) {
               boolean on = item.checked.getAsBoolean();
               Ui.glyph(ctx, on ? Glyph.CHECK : Glyph.DOT, tx - 2, ry + 3, 8, on ? Pal.accent : Ui.alpha(Pal.textDim, 0.4F));
               tx += 10;
            } else if (item.glyph != null) {
               Ui.glyph(ctx, item.glyph, tx - 2, ry + 3, 8, item.danger ? Pal.danger : Pal.textDim);
               tx += 10;
            }

            Ui.text(ctx, Ui.fit(item.label, this.x + this.w - 6 - tx), tx, Ui.textY(ry, ROW), color);
         }

         ctx.disableScissor();
         this.scroll.bar(ctx, this.x + this.w - 2, this.y + 3, this.h - 6);
      }

      @Override
      void click(int mx, int my, int button) {
         int i = (my - (this.y + 3) + this.scroll.offset()) / ROW;
         if (i >= 0 && i < this.items.size()) {
            Item item = this.items.get(i);
            Ui.press(item);
            Popup.close();
            if (item.run != null) item.run.run();
         }
      }

      @Override
      void scrolled(double amount) {
         this.scroll.by(amount);
      }

      @Override
      boolean key(int key) {
         if (key == InputConstants.KEY_DOWN) {
            this.keyed = Math.min(this.items.size() - 1, this.keyed + 1);
            return true;
         } else if (key == InputConstants.KEY_UP) {
            this.keyed = Math.max(0, this.keyed - 1);
            return true;
         } else if ((key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER) && this.keyed >= 0) {
            Item item = this.items.get(this.keyed);
            Popup.close();
            if (item.run != null) item.run.run();
            return true;
         }

         return false;
      }

      private record Item(String label, Glyph glyph, Runnable run, BooleanSupplier checked, boolean danger) {
      }
   }

   // ---- an editor in a popover (colour) -----------------------------------------------------------------------

   static final class Pop extends Popup {
      private final Editor editor;

      Pop(Object owner, Editor editor) {
         super(owner);
         this.editor = editor;
      }

      Pop show(int ax, int ay, int aw, int ah, int width, int height) {
         this.anchor(ax, ay, aw, ah, width, height);
         Popup.open(this);
         return this;
      }

      @Override
      void render(GuiGraphicsExtractor ctx, int mx, int my) {
         Ui.text(ctx, Ui.fit(this.editor.title, this.w - 12), this.x + 6, this.y + 5, Pal.title);
         this.editor.renderBare(ctx, this.x + 2, this.y + 16, this.w - 4, this.h - 18, mx, my);
      }

      @Override
      void click(int mx, int my, int button) {
         this.editor.clickBare(mx, my, button);
      }

      @Override
      void scrolled(double amount) {
         this.editor.scrolled(amount);
      }
   }
}
