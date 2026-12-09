package com.jfant.specter.phone.apps;

import com.google.gson.JsonObject;
import com.jfant.specter.phone.api.AppSetting;
import com.jfant.specter.phone.api.PhoneApplication;
import com.jfant.specter.phone.core.PhoneTheme;
import com.jfant.specter.phone.ui.Glyph;
import com.jfant.specter.phone.ui.PhoneCanvas;
import com.jfant.specter.phone.ui.PhoneUi;
import com.jfant.specter.phone.ui.TextInput;
import com.jfant.specter.web.WebEngine;
import com.jfant.specter.web.WebView;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;

/**
 * Browser: the same Chromium as the Web Browse module, on the phone's screen. Address bar on top (a web address, or
 * anything else to search Google), the page in the middle, back / forward / home / YouTube / reload at the bottom.
 * Tap the page and it takes the keyboard (Backspace and letters go to the page); Esc puts the phone away and the page
 * keeps playing in the background.
 */
public final class BrowserApp extends PhoneApplication {
   private static final String HOME = "https://www.google.com";
   private static final float BAR_H = 22.0F;
   private static final float TOOL_H = 26.0F;
   private static final int FPS = 30;
   private static final int FPS_HIDDEN = 2;
   private static final AppSetting<Double> ZOOM = AppSetting.number("zoom", "Page zoom", "How big pages are drawn on the phone, in percent.", 100, 30, 150, 10);

   @Nullable
   private WebView view;
   private boolean pageFocused;
   private boolean pressing;
   private boolean wasTyping;
   private boolean slowed;
   private long lastFrame;
   private String savedUrl = "";
   private double zoom = -1;
   private float lastMx = Float.NaN;
   private float lastMy = Float.NaN;
   // the page box this frame, in phone points
   private float px;
   private float py;
   private float pw;
   private float ph;

   @Override
   protected void onOpen() {
      WebEngine.start();
   }

   @Override
   protected void onClose() {
      this.pageFocused = false;
      this.pressing = false;
      if (this.view != null) {
         this.view.mouseExit();
         this.view.focus(false);
      }
   }

   /**
    * Runs always (the app is a background app): once the page hasn't been drawn for half a second (phone put away, or
    * another app in front) it keeps running - a video keeps its sound - but is hardly redrawn.
    */
   @Override
   public void backgroundTick() {
      if (this.view != null && !this.slowed && System.nanoTime() - this.lastFrame > 500_000_000L) {
         this.slowed = true;
         this.pageFocused = false;
         this.pressing = false;
         this.view.focus(false);
         this.view.frameRate(FPS_HIDDEN);
      }
   }

   @Override
   protected void onDestroy() {
      this.save();
      if (this.view != null) {
         this.view.close();
         this.view = null;
      }
   }

   @Override
   public void tick() {
      this.save();
      this.applyZoom();
   }

   private void applyZoom() {
      double z = ZOOM.get(this.phone());
      if (this.view != null && z != this.zoom) {
         this.zoom = z;
         this.view.zoom(z);
      }
   }

   @Override
   public List<AppSetting<?>> settings() {
      return List.of(ZOOM);
   }

   private void save() {
      if (this.view == null) return;
      String url = this.view.url();
      if (url == null || !url.startsWith("http") || url.equals(this.savedUrl)) return;
      this.savedUrl = url;
      this.phone().storage().addProperty("last", url);
      this.phone().saveStorage();
   }

   private String startUrl() {
      JsonObject s = this.phone().storage();
      if (s.has("last")) {
         String last = s.get("last").getAsString();
         if (last.startsWith("http")) return last;
      }
      return HOME;
   }

   @Override
   public boolean back() {
      if (this.view != null && this.view.canBack()) {
         this.view.back();
         return true;
      }
      return false;
   }

   @Override
   public boolean wantsKeyboard() {
      return this.pageFocused && this.view != null;
   }

   // ---- drawing ----

   @Override
   public void render(PhoneCanvas c, PhoneUi ui, float mx, float my, float delta) {
      PhoneTheme t = c.theme();
      long now = System.nanoTime();
      if (now - this.lastFrame > 300_000_000L) {
         // back after the phone was away: the page only takes the keyboard again once it is tapped
         this.pageFocused = false;
         this.pressing = false;
      }
      this.lastFrame = now;
      if (this.slowed && this.view != null) {
         this.slowed = false;
         this.view.frameRate(FPS);
      }
      c.rect(0, 0, c.width, c.height, t.background());
      float top = PhoneCanvas.SAFE_TOP + 3;
      float bottom = c.height - PhoneCanvas.SAFE_BOTTOM;
      this.px = 0;
      this.py = top + BAR_H + 4;
      this.pw = c.width;
      this.ph = bottom - TOOL_H - this.py;

      if (this.view == null && WebEngine.ready()) {
         this.view = WebEngine.open(this.startUrl(), c.pixels(this.pw), c.pixels(this.ph), FPS);
         this.zoom = -1;
         this.applyZoom();
      }
      WebView v = this.view;
      this.addressBar(c, ui, v, top);

      // the page
      Identifier tex = null;
      if (v != null) {
         v.resize(c.pixels(this.pw), c.pixels(this.ph));
         tex = v.texture();
      }
      if (tex != null && v.painted()) {
         c.image(tex, this.px, this.py, this.pw, this.ph);
         if (v.loading()) {
            long time = System.currentTimeMillis() % 1200L;
            float bar = this.pw / 4;
            float from = (this.pw + bar) * time / 1200.0F - bar;
            c.rect(Math.max(0, from), this.py, Math.min(this.pw, from + bar) - Math.max(0, from), 1.2F, t.accent());
         }
      } else {
         c.rect(this.px, this.py, this.pw, this.ph, t.surface());
         float cy = this.py + this.ph / 2;
         if (WebEngine.stage() == WebEngine.Stage.FAILED || !WebEngine.supported()) {
            c.glyphAt(Glyph.GLOBE, c.width / 2, cy - 16, 18, t.textFaint());
         } else {
            ui.spinner(c.width / 2, cy - 14, 7, t.accent());
         }
         String status = WebEngine.supported() ? WebEngine.status() : "The browser needs 64-bit Windows";
         c.paragraph(status, 14, cy + 2, c.width - 28, PhoneTheme.SMALL, t.textDim(), 3);
         if (WebEngine.stage() == WebEngine.Stage.DOWNLOADING) {
            float bw = c.width - 40;
            c.round(20, cy + 22, bw, 3, 1.5F, t.surfaceHigh());
            c.round(20, cy + 22, Math.max(3, bw * WebEngine.progress()), 3, 1.5F, t.accent());
            c.textCentered("Only the first time (about 170 MB)", c.width / 2, cy + 30, PhoneTheme.CAPTION, t.textFaint());
         }
      }

      // toolbar
      float ty = bottom - TOOL_H / 2;
      float step = c.width / 5;
      boolean ready = v != null;
      ui.iconButton(step * 0.5F, ty, 10, Glyph.BACK, t.text(), ready && v.canBack() ? v::back : null);
      ui.iconButton(step * 1.5F, ty, 10, Glyph.CHEVRON, t.text(), ready && v.canForward() ? v::forward : null);
      ui.iconButton(step * 2.5F, ty, 10, Glyph.HOME, t.text(), ready ? () -> v.load(HOME) : null);
      ui.iconButton(step * 3.5F, ty, 10, Glyph.PLAY, 0xFFFF3B3B, ready ? () -> v.load("https://www.youtube.com") : null);
      ui.iconButton(step * 4.5F, ty, 10, ready && v.loading() ? Glyph.CLOSE : Glyph.REFRESH, t.text(), ready ? v::reloadOrStop : null);

      // hover effects on the page
      if (v != null && !this.pressing && (mx != this.lastMx || my != this.lastMy)) {
         if (this.onPage(mx, my)) {
            int[] p = this.toPage(mx, my);
            v.mouseMove(p[0], p[1]);
         } else if (this.onPage(this.lastMx, this.lastMy)) {
            v.mouseExit();
         }
      }
      this.lastMx = mx;
      this.lastMy = my;
   }

   private void addressBar(PhoneCanvas c, PhoneUi ui, @Nullable WebView v, float top) {
      TextInput field = ui.field("url");
      field.maxLength = 2048;
      field.placeholder = "Search Google or type a web address";
      field.onSubmit = () -> {
         if (this.view != null && !field.get().isBlank()) this.view.go(field.get());
         ui.focus(null);
      };
      boolean typing = ui.typing();
      if (typing && !this.wasTyping) {
         // just tapped: the whole address, selected, so typing replaces it
         this.pageFocused = false;
         if (v != null) {
            v.focus(false);
            field.set(v.url());
         }
         field.selectAll();
      } else if (!typing && v != null) {
         String shown = shortUrl(v.url());
         if (!shown.equals(field.get())) field.set(shown);
      }
      this.wasTyping = typing;
      ui.textField(field, 8, top, c.width - 16, BAR_H);
   }

   private static String shortUrl(String url) {
      String s = url == null ? "" : url;
      if (s.startsWith("https://")) s = s.substring(8);
      else if (s.startsWith("http://")) s = s.substring(7);
      if (s.startsWith("www.")) s = s.substring(4);
      return s;
   }

   // ---- input (only what the widgets above didn't take) ----

   private boolean onPage(float x, float y) {
      return x >= this.px && x < this.px + this.pw && y >= this.py && y < this.py + this.ph;
   }

   private int[] toPage(float x, float y) {
      WebView v = this.view;
      int w = v == null ? 1 : v.pageW();
      int h = v == null ? 1 : v.pageH();
      int ix = (int)Math.floor((x - this.px) / this.pw * w);
      int iy = (int)Math.floor((y - this.py) / this.ph * h);
      return new int[]{Math.clamp(ix, 0, w - 1), Math.clamp(iy, 0, h - 1)};
   }

   private static int mods() {
      Minecraft mc = Minecraft.getInstance();
      int m = 0;
      if (mc.hasShiftDown()) m |= InputConstants.MOD_SHIFT;
      if (mc.hasControlDown()) m |= InputConstants.MOD_CONTROL;
      return m;
   }

   /** Phone buttons (0 left, 1 right, 2 middle) to Minecraft's. */
   private static int mcButton(int button) {
      return switch (button) {
         case 1 -> InputConstants.MOUSE_BUTTON_RIGHT;
         case 2 -> InputConstants.MOUSE_BUTTON_MIDDLE;
         default -> InputConstants.MOUSE_BUTTON_LEFT;
      };
   }

   @Override
   public boolean mouseClicked(float x, float y, int button) {
      WebView v = this.view;
      if (v == null || button > 2 || !this.onPage(x, y)) {
         this.pageFocused = false;
         return false;
      }
      this.pageFocused = true;
      this.pressing = true;
      v.focus(true);
      int[] p = this.toPage(x, y);
      v.mouseButton(p[0], p[1], mcButton(button), true, mods());
      return true;
   }

   @Override
   public boolean mouseDragged(float x, float y, int button, float dx, float dy) {
      if (!this.pressing || this.view == null) return false;
      int[] p = this.toPage(x, y);
      this.view.mouseMove(p[0], p[1]);
      return true;
   }

   @Override
   public boolean mouseReleased(float x, float y, int button) {
      if (!this.pressing || this.view == null) return false;
      int[] p = this.toPage(x, y);
      this.view.mouseButton(p[0], p[1], mcButton(button), false, mods());
      if (!this.view.buttonsDown()) this.pressing = false;
      return true;
   }

   @Override
   public boolean mouseScrolled(float x, float y, double amount) {
      if (this.view == null || !this.onPage(x, y)) return false;
      int[] p = this.toPage(x, y);
      this.view.wheel(p[0], p[1], amount, 0.0, 100.0, mods());
      return true;
   }

   @Override
   public boolean keyPressed(int key, int modifiers) {
      if (!this.wantsKeyboard()) return false;
      this.view.key(key, modifiers, true);
      return true;
   }

   @Override
   public boolean keyReleased(int key, int modifiers) {
      if (!this.wantsKeyboard()) return false;
      this.view.key(key, modifiers, false);
      return true;
   }

   @Override
   public boolean charTyped(int codePoint) {
      if (!this.wantsKeyboard()) return false;
      this.view.typed(codePoint);
      return true;
   }
}
