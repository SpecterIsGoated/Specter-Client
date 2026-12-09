package com.jfant.specter.web;

import com.jfant.specter.modules.WebBrowse;
import com.jfant.specter.render.CardText;
import com.jfant.specter.render.PurpleCard;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.cursor.CursorTypes;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * Open while you use Web Browse: frees the mouse, shows the toolbar (back, forward, reload, address bar, home, YouTube,
 * close) and sends clicks, scrolling and typing to the page. Drag the toolbar to move the window, drag an edge or a
 * corner to resize it; letting go snaps it to the nearest corner. Esc goes back to the game; the page stays on screen.
 */
public final class WebScreen extends Screen {
   private static final int BAR = 16;
   private static final int BTN = 14;
   private static final int EDGE = 4;
   private static final int ACCENT = 0xFFFF6EC7;

   private enum Grab {
      NONE,
      PAGE,
      MOVE,
      RESIZE
   }

   private final WebBrowse module;
   private Grab grab = Grab.NONE;
   // the window while it is being moved/resized (else null: read from the module)
   private float[] live;
   private float grabX;
   private float grabY;
   private float[] grabRect;
   private int resizeEdges;
   private int pageButton;
   // address bar
   private boolean typingUrl;
   private String urlText = "";
   private boolean urlSelected;

   public WebScreen(WebBrowse module) {
      super(Component.literal("Web Browse"));
      this.module = module;
   }

   @Override
   protected void init() {
      // SDL3 only delivers typed characters while text input is on
      this.minecraft.textInputManager().startTextInput(this);
      WebView v = this.module.view();
      if (v != null) v.focus(true);
   }

   @Override
   public void removed() {
      this.minecraft.textInputManager().stopTextInput(this);
      WebView v = this.module.view();
      if (v != null) {
         v.mouseExit();
         v.focus(false);
      }
   }

   @Override
   public boolean isPauseScreen() {
      return false;
   }

   @Override
   public boolean shouldCloseOnEsc() {
      return false;
   }

   @Override
   public void extractBackground(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float delta) {
      // no blur or dimming: the game stays visible around the window
   }

   private float[] rect() {
      return this.live != null ? this.live : this.module.rect();
   }

   /** Toolbar y: above the page, or under it when the page is at the top of the screen. */
   private int barY(float[] r) {
      int above = Math.round(r[1]) - 2 - BAR;
      return above >= 0 ? above : Math.round(r[1] + r[3]) + 2;
   }

   // ---- drawing ----

   @Override
   public void extractRenderState(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float delta) {
      float[] r = this.rect();
      this.module.draw(ctx, r, 1.0F, true);
      WebView v = this.module.view();
      int x = Math.round(r[0]);
      int w = Math.round(r[2]);
      int by = this.barY(r);
      PurpleCard.bubble(ctx, x - 2, by, x + w + 2, by + BAR);
      int bx = x + 1;
      boolean ready = v != null;
      bx = this.button(ctx, bx, by, Icon.BACK, ready && v.canBack(), mouseX, mouseY);
      bx = this.button(ctx, bx, by, Icon.FORWARD, ready && v.canForward(), mouseX, mouseY);
      bx = this.button(ctx, bx, by, ready && v.loading() ? Icon.STOP : Icon.RELOAD, ready, mouseX, mouseY);
      bx = this.button(ctx, bx, by, Icon.HOME, ready, mouseX, mouseY);
      int right = x + w - 1;
      int closeX = right - BTN;
      int hideX = closeX - BTN;
      int ytX = hideX - BTN - 4;
      this.button(ctx, ytX, by, Icon.YOUTUBE, ready, mouseX, mouseY);
      this.button(ctx, hideX, by, Icon.HIDE, true, mouseX, mouseY);
      this.button(ctx, closeX, by, Icon.CLOSE, true, mouseX, mouseY);
      // address bar
      int fx = bx + 2;
      int fw = ytX - 2 - fx;
      if (fw > 20) this.addressBar(ctx, v, fx, by + 2, fw, BAR - 4, mouseX, mouseY);
      // resize grips in the corners
      int y = Math.round(r[1]);
      int h = Math.round(r[3]);
      grip(ctx, x - 2, y - 2, 1, 1);
      grip(ctx, x + w + 2, y - 2, -1, 1);
      grip(ctx, x - 2, y + h + 2, 1, -1);
      grip(ctx, x + w + 2, y + h + 2, -1, -1);
      this.cursor(ctx, mouseX, mouseY);
   }

   @Override
   public void mouseMoved(double mx, double my) {
      // hover effects on the page (dragging inside the page goes through mouseDragged)
      WebView v = this.module.view();
      if (v == null || this.grab != Grab.NONE) return;
      if (this.onPage(mx, my)) {
         int[] p = this.toPage(mx, my);
         v.mouseMove(p[0], p[1]);
      } else {
         v.mouseExit();
      }
   }

   private enum Icon {
      BACK,
      FORWARD,
      RELOAD,
      STOP,
      HOME,
      YOUTUBE,
      HIDE,
      CLOSE
   }

   private int button(GuiGraphicsExtractor ctx, int x, int y, Icon icon, boolean enabled, int mx, int my) {
      boolean hover = enabled && mx >= x && mx < x + BTN && my >= y + 1 && my < y + BAR - 1;
      if (hover) PurpleCard.fillRounded(ctx, x, y + 1, x + BTN, y + BAR - 1, 3, 15, 0x50FFFFFF, 0x50FFFFFF);
      int color = enabled ? 0xFFFFFFFF : 0x60FFFFFF;
      // 7x7 pixel icons, centred in the button
      icon(ctx, icon, x + (BTN - 7) / 2, y + (BAR - 7) / 2, color, enabled);
      return x + BTN;
   }

   private static void px(GuiGraphicsExtractor ctx, int x, int y, int w, int h, int color) {
      ctx.fill(x, y, x + w, y + h, color);
   }

   private static void icon(GuiGraphicsExtractor ctx, Icon icon, int x, int y, int c, boolean enabled) {
      switch (icon) {
         case BACK -> {
            for (int i = 0; i < 4; i++) px(ctx, x + i, y + 3 - i, 1, 1 + 2 * i, c);
            px(ctx, x + 4, y + 2, 3, 3, c);
         }
         case FORWARD -> {
            for (int i = 0; i < 4; i++) px(ctx, x + 6 - i, y + 3 - i, 1, 1 + 2 * i, c);
            px(ctx, x, y + 2, 3, 3, c);
         }
         case RELOAD -> {
            // open ring with an arrow head at the top right
            px(ctx, x + 2, y, 3, 1, c);
            px(ctx, x + 1, y + 1, 1, 1, c);
            px(ctx, x, y + 2, 1, 3, c);
            px(ctx, x + 1, y + 5, 1, 1, c);
            px(ctx, x + 2, y + 6, 3, 1, c);
            px(ctx, x + 5, y + 5, 1, 1, c);
            px(ctx, x + 6, y + 3, 1, 2, c);
            px(ctx, x + 4, y + 1, 3, 1, c);
            px(ctx, x + 6, y, 1, 3, c);
         }
         case STOP, CLOSE -> {
            for (int i = 0; i < 7; i++) {
               px(ctx, x + i, y + i, 1, 1, c);
               px(ctx, x + 6 - i, y + i, 1, 1, c);
            }
         }
         case HOME -> {
            px(ctx, x + 3, y, 1, 1, c);
            px(ctx, x + 2, y + 1, 3, 1, c);
            px(ctx, x + 1, y + 2, 5, 1, c);
            px(ctx, x, y + 3, 7, 1, c);
            px(ctx, x + 1, y + 4, 2, 3, c);
            px(ctx, x + 4, y + 4, 2, 3, c);
         }
         case YOUTUBE -> {
            int red = enabled ? 0xFFFF2A2A : 0x60FF2A2A;
            px(ctx, x, y + 1, 7, 5, red);
            // white play triangle
            px(ctx, x + 2, y + 2, 1, 3, c);
            px(ctx, x + 3, y + 2, 1, 3, c);
            px(ctx, x + 4, y + 3, 1, 1, c);
         }
         case HIDE -> px(ctx, x, y + 5, 7, 1, c);
      }
   }

   private void addressBar(GuiGraphicsExtractor ctx, WebView v, int x, int y, int w, int h, int mx, int my) {
      int edge = this.typingUrl ? ACCENT : 0x60FFFFFF;
      PurpleCard.fillRounded(ctx, x, y, x + w, y + h, 3, 15, 0xA0140A24, 0xA0140A24);
      PurpleCard.strokeRounded(ctx, x, y, x + w, y + h, 3, edge, edge);
      String text;
      int color;
      if (this.typingUrl) {
         text = this.urlText;
         color = 0xFFFFFFFF;
      } else if (v != null && !v.url().isEmpty()) {
         text = shortUrl(v.url());
         color = 0xFFD8C8F0;
      } else {
         text = "Search Google or type a web address";
         color = 0x90FFFFFF;
      }
      int inner = w - 8;
      int tw = CardText.width(text);
      // while typing, keep the end (where the caret is) in view
      int shift = this.typingUrl && tw > inner ? tw - inner : 0;
      ctx.enableScissor(x + 3, y, x + w - 3, y + h);
      if (this.typingUrl && this.urlSelected && !text.isEmpty()) {
         ctx.fill(x + 4 - shift, y + 2, x + 4 - shift + tw, y + h - 2, 0x80FF6EC7);
      }
      String shown = this.typingUrl ? text : CardText.fit(text, inner);
      CardText.draw(ctx, shown, x + 4 - shift, y + (h - 8) / 2.0F, color, false);
      if (this.typingUrl && (System.currentTimeMillis() / 500L) % 2L == 0L) {
         int cx = x + 4 - shift + tw;
         ctx.fill(cx, y + 2, cx + 1, y + h - 2, 0xFFFFFFFF);
      }
      ctx.disableScissor();
   }

   private static String shortUrl(String url) {
      String s = url;
      if (s.startsWith("https://")) s = s.substring(8);
      else if (s.startsWith("http://")) s = s.substring(7);
      if (s.startsWith("www.")) s = s.substring(4);
      return s;
   }

   private static void grip(GuiGraphicsExtractor ctx, int cx, int cy, int dx, int dy) {
      for (int i = 0; i < 4; i++) {
         int x = cx + dx * i;
         int y = cy + dy * (3 - i);
         ctx.fill(Math.min(x, x + dx), Math.min(y, y + dy * (i + 1)), Math.max(x, x + dx), Math.max(y, y + dy * (i + 1)), 0xC0FF6EC7);
      }
   }

   private void cursor(GuiGraphicsExtractor ctx, int mx, int my) {
      if (this.grab == Grab.MOVE) {
         ctx.requestCursor(CursorTypes.RESIZE_ALL);
         return;
      }
      int edges = this.grab == Grab.RESIZE ? this.resizeEdges : this.edgesAt(mx, my);
      if (edges != 0) {
         boolean horizontal = (edges & 3) != 0;
         boolean vertical = (edges & 12) != 0;
         ctx.requestCursor(horizontal && vertical ? CursorTypes.RESIZE_ALL : horizontal ? CursorTypes.RESIZE_EW : CursorTypes.RESIZE_NS);
      } else if (this.onAddress(mx, my)) {
         ctx.requestCursor(CursorTypes.IBEAM);
      }
   }

   // ---- hit testing ----

   private boolean onPage(double mx, double my) {
      float[] r = this.rect();
      return mx >= r[0] && mx < r[0] + r[2] && my >= r[1] && my < r[1] + r[3];
   }

   private int[] toPage(double mx, double my) {
      float[] r = this.rect();
      WebView v = this.module.view();
      int pw = v == null ? 1 : v.pageW();
      int ph = v == null ? 1 : v.pageH();
      int px = (int)Math.floor((mx - r[0]) / r[2] * pw);
      int py = (int)Math.floor((my - r[1]) / r[3] * ph);
      return new int[]{Math.clamp(px, 0, pw - 1), Math.clamp(py, 0, ph - 1)};
   }

   private boolean onBar(double mx, double my) {
      float[] r = this.rect();
      int by = this.barY(r);
      return mx >= r[0] - 2 && mx < r[0] + r[2] + 2 && my >= by && my < by + BAR;
   }

   private int[] addressBox() {
      float[] r = this.rect();
      int x = Math.round(r[0]);
      int w = Math.round(r[2]);
      int fx = x + 1 + 4 * BTN + 2;
      int ytX = x + w - 1 - 3 * BTN - 4;
      return new int[]{fx, this.barY(r) + 2, ytX - 2 - fx, BAR - 4};
   }

   private boolean onAddress(double mx, double my) {
      int[] b = this.addressBox();
      return b[2] > 20 && mx >= b[0] && mx < b[0] + b[2] && my >= b[1] && my < b[1] + b[3];
   }

   /** Which window edges are under the mouse: 1 left, 2 right, 4 top, 8 bottom. */
   private int edgesAt(double mx, double my) {
      float[] r = this.rect();
      float x0 = r[0] - 2;
      float y0 = r[1] - 2;
      float x1 = r[0] + r[2] + 2;
      float y1 = r[1] + r[3] + 2;
      if (mx < x0 - EDGE || mx > x1 + EDGE || my < y0 - EDGE || my > y1 + EDGE) return 0;
      if (this.onBar(mx, my)) return 0;
      int e = 0;
      if (Math.abs(mx - x0) <= EDGE) e |= 1;
      if (Math.abs(mx - x1) <= EDGE) e |= 2;
      if (Math.abs(my - y0) <= EDGE) e |= 4;
      if (Math.abs(my - y1) <= EDGE) e |= 8;
      // inside the page only the outer 2-unit frame counts, so clicks near the page edge still reach the page
      if (this.onPage(mx, my)) return 0;
      return e;
   }

   /** Toolbar button under the mouse: 0..3 left group (back, forward, reload, home), 10 YouTube, 11 hide, 12 close. */
   private int buttonAt(double mx, double my) {
      if (!this.onBar(mx, my)) return -1;
      float[] r = this.rect();
      int x = Math.round(r[0]);
      int w = Math.round(r[2]);
      for (int i = 0; i < 4; i++) {
         int bx = x + 1 + i * BTN;
         if (mx >= bx && mx < bx + BTN) return i;
      }
      int closeX = x + w - 1 - BTN;
      int hideX = closeX - BTN;
      int ytX = hideX - BTN - 4;
      if (mx >= closeX && mx < closeX + BTN) return 12;
      if (mx >= hideX && mx < hideX + BTN) return 11;
      if (mx >= ytX && mx < ytX + BTN) return 10;
      return -1;
   }

   // ---- mouse ----

   @Override
   public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
      double mx = event.x();
      double my = event.y();
      WebView v = this.module.view();
      boolean left = event.button() == InputConstants.MOUSE_BUTTON_LEFT;
      int button = this.buttonAt(mx, my);
      if (button >= 0 && left) {
         this.press(button, v);
         return true;
      }
      if (left && this.onAddress(mx, my)) {
         if (!this.typingUrl) {
            this.typingUrl = true;
            this.urlText = v == null ? "" : v.url();
            this.urlSelected = true;
         } else {
            this.urlSelected = false;
         }
         return true;
      }
      this.typingUrl = false;
      int edges = this.edgesAt(mx, my);
      if (left && edges != 0) {
         this.startGrab(Grab.RESIZE, mx, my);
         this.resizeEdges = edges;
         return true;
      }
      if (left && this.onBar(mx, my)) {
         this.startGrab(Grab.MOVE, mx, my);
         return true;
      }
      if (v != null && this.onPage(mx, my)) {
         int[] p = this.toPage(mx, my);
         v.focus(true);
         v.mouseButton(p[0], p[1], event.button(), true, event.modifiers());
         this.grab = Grab.PAGE;
         this.pageButton = event.button();
         return true;
      }
      return false;
   }

   private void startGrab(Grab kind, double mx, double my) {
      this.grab = kind;
      this.grabX = (float)mx;
      this.grabY = (float)my;
      this.grabRect = this.module.rect().clone();
      this.live = this.grabRect.clone();
   }

   private void press(int button, WebView v) {
      switch (button) {
         case 0 -> {
            if (v != null) v.back();
         }
         case 1 -> {
            if (v != null) v.forward();
         }
         case 2 -> {
            if (v != null) v.reloadOrStop();
         }
         case 3 -> {
            if (v != null) v.load(this.module.home());
         }
         case 10 -> {
            if (v != null) v.load("https://www.youtube.com");
         }
         case 11 -> this.onClose();
         case 12 -> {
            // turns Web Browse off (closes the page and stops its sound)
            this.onClose();
            if (this.module.isActive()) this.module.toggle();
         }
         default -> {
         }
      }
   }

   @Override
   public boolean mouseReleased(MouseButtonEvent event) {
      double mx = event.x();
      double my = event.y();
      if (this.grab == Grab.MOVE || this.grab == Grab.RESIZE) {
         float[] r = this.live;
         this.grab = Grab.NONE;
         this.live = null;
         if (r != null) this.module.place(r[0], r[1], r[2], r[3]);
         return true;
      }
      WebView v = this.module.view();
      if (v != null && (this.grab == Grab.PAGE || this.onPage(mx, my))) {
         int[] p = this.toPage(mx, my);
         v.mouseButton(p[0], p[1], event.button(), false, event.modifiers());
         if (!v.buttonsDown()) this.grab = Grab.NONE;
         return true;
      }
      this.grab = Grab.NONE;
      return false;
   }

   @Override
   public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
      double mx = event.x();
      double my = event.y();
      int sw = this.width;
      int sh = this.height;
      if (this.grab == Grab.MOVE) {
         float[] g = this.grabRect;
         float nx = Math.clamp(g[0] + (float)mx - this.grabX, 0.0F, Math.max(0.0F, sw - g[2]));
         float ny = Math.clamp(g[1] + (float)my - this.grabY, 0.0F, Math.max(0.0F, sh - g[3]));
         this.live = new float[]{nx, ny, g[2], g[3]};
         return true;
      }
      if (this.grab == Grab.RESIZE) {
         float[] g = this.grabRect;
         float ddx = (float)mx - this.grabX;
         float ddy = (float)my - this.grabY;
         float x0 = g[0];
         float y0 = g[1];
         float x1 = g[0] + g[2];
         float y1 = g[1] + g[3];
         if ((this.resizeEdges & 1) != 0) x0 = Math.clamp(x0 + ddx, 0.0F, x1 - WebBrowse.MIN_W);
         if ((this.resizeEdges & 2) != 0) x1 = Math.clamp(x1 + ddx, x0 + WebBrowse.MIN_W, sw);
         if ((this.resizeEdges & 4) != 0) y0 = Math.clamp(y0 + ddy, 0.0F, y1 - WebBrowse.MIN_H);
         if ((this.resizeEdges & 8) != 0) y1 = Math.clamp(y1 + ddy, y0 + WebBrowse.MIN_H, sh);
         this.live = new float[]{x0, y0, x1 - x0, y1 - y0};
         return true;
      }
      if (this.grab == Grab.PAGE) {
         WebView v = this.module.view();
         if (v != null) {
            int[] p = this.toPage(mx, my);
            v.mouseMove(p[0], p[1]);
         }
         return true;
      }
      return false;
   }

   @Override
   public boolean mouseScrolled(double mx, double my, double horizontal, double vertical) {
      WebView v = this.module.view();
      if (v != null && this.onPage(mx, my)) {
         int[] p = this.toPage(mx, my);
         int mods = 0;
         if (this.minecraft.hasControlDown()) mods |= InputConstants.MOD_CONTROL;
         if (this.minecraft.hasShiftDown()) mods |= InputConstants.MOD_SHIFT;
         v.wheel(p[0], p[1], vertical, horizontal, this.module.scrollPixels(), mods);
         return true;
      }
      return false;
   }

   // ---- keyboard ----

   @Override
   public boolean keyPressed(KeyEvent event) {
      int key = event.key();
      boolean control = (event.modifiers() & InputConstants.MOD_CONTROL) != 0;
      if (this.typingUrl) {
         this.urlKey(key, control);
         return true;
      }
      if (key == InputConstants.KEY_ESCAPE) {
         this.onClose();
         return true;
      }
      // Ctrl+L focuses the address bar, like a normal browser
      if (control && key == InputConstants.KEY_L) {
         WebView v = this.module.view();
         this.typingUrl = true;
         this.urlText = v == null ? "" : v.url();
         this.urlSelected = true;
         return true;
      }
      WebView v = this.module.view();
      if (v != null) v.key(key, event.modifiers(), true);
      return true;
   }

   @Override
   public boolean keyReleased(KeyEvent event) {
      if (this.typingUrl) return true;
      WebView v = this.module.view();
      if (v != null) v.key(event.key(), event.modifiers(), false);
      return true;
   }

   @Override
   public boolean charTyped(CharacterEvent event) {
      int cp = event.codepoint();
      if (this.typingUrl) {
         if (cp >= 32 && cp != 127) {
            if (this.urlSelected) this.urlText = "";
            this.urlSelected = false;
            if (this.urlText.length() < 2048) this.urlText += new String(Character.toChars(cp));
         }
         return true;
      }
      WebView v = this.module.view();
      if (v != null) v.typed(cp);
      return true;
   }

   private void urlKey(int key, boolean control) {
      if (key == InputConstants.KEY_ESCAPE) {
         this.typingUrl = false;
      } else if (key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER) {
         WebView v = this.module.view();
         if (v != null && !this.urlText.isBlank()) v.go(this.urlText);
         this.typingUrl = false;
      } else if (key == InputConstants.KEY_BACKSPACE) {
         if (this.urlSelected) this.urlText = "";
         else if (!this.urlText.isEmpty()) this.urlText = this.urlText.substring(0, this.urlText.offsetByCodePoints(this.urlText.length(), -1));
         this.urlSelected = false;
      } else if (control && key == InputConstants.KEY_A) {
         this.urlSelected = true;
      } else if (control && key == InputConstants.KEY_C) {
         this.minecraft.keyboardHandler.setClipboard(this.urlText);
      } else if (control && key == InputConstants.KEY_V) {
         String paste = this.minecraft.keyboardHandler.getClipboard().replaceAll("[\\r\\n]+", " ").strip();
         this.urlText = (this.urlSelected ? "" : this.urlText) + paste;
         this.urlSelected = false;
      }
   }

   @Override
   public void onClose() {
      this.minecraft.gui.setScreen(null);
   }
}
