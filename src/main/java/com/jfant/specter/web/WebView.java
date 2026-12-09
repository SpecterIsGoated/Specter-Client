package com.jfant.specter.web;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import java.awt.Component;
import java.awt.Rectangle;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.IntBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import org.cef.CefBrowserSettings;
import org.cef.CefClient;
import org.cef.browser.SpecterOsrBrowser;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.system.MemoryUtil;

/**
 * One open web page: the Chromium browser, the texture its frames go into, and input forwarding. Frames arrive on
 * Chromium's thread and are swizzled (BGRA to RGBA) into a staging array there; the render thread copies the latest one
 * into the texture when it draws. Positions passed to the input methods are page pixels.
 */
public final class WebView implements SpecterOsrBrowser.Painter {
   /** AWT events need a source component; nothing is ever shown (Minecraft runs AWT headless). */
   private static final Component SOURCE = new Component() {
      private static final long serialVersionUID = 1L;
   };
   private static final int MAX_PIXELS = 2560 * 1440;
   private static final long RETIRE_NANOS = 1_000_000_000L;
   private static final long RESIZE_EVERY_NANOS = 120_000_000L;
   private static int nextTexture;

   final SpecterOsrBrowser browser;
   private final Object lock = new Object();
   // staging, guarded by lock
   private int[] frame = new int[0];
   private int frameW;
   private int frameH;
   private int[] popup;
   private int popupW;
   private int popupH;
   private Rectangle popupAt;
   private boolean dirty;
   // render thread only
   private Tex texture;
   private Identifier textureId;
   private final ArrayDeque<Object[]> retired = new ArrayDeque<>();
   private int viewW = 1;
   private int viewH = 1;
   private int wantW = 1;
   private int wantH = 1;
   private long lastResize;
   private double zoomPercent = 100.0;
   // page state, written by Chromium's thread
   volatile String url = "";
   volatile String title = "";
   volatile boolean loading;
   volatile boolean canBack;
   volatile boolean canForward;
   volatile boolean painted;
   private volatile boolean closed;
   // mouse
   private int buttons;
   private long lastPress;
   private int lastPressX;
   private int lastPressY;
   private int lastPressButton;
   private int clicks;
   private int mouseX = -1;
   private int mouseY = -1;

   WebView(CefClient client, String startUrl, int width, int height, int fps) {
      CefBrowserSettings settings = new CefBrowserSettings();
      settings.windowless_frame_rate = Math.clamp(fps, 1, 60);
      this.browser = new SpecterOsrBrowser(client, startUrl, settings, this);
      this.viewW = this.wantW = clampW(width, height);
      this.viewH = this.wantH = clampH(width, height);
      this.browser.resize(this.viewW, this.viewH);
      this.browser.createImmediately();
      this.lastResize = System.nanoTime();
   }

   // ---- frames (Chromium thread) ----

   @Override
   public void paint(boolean isPopup, ByteBuffer buffer, int width, int height) {
      if (this.closed || width <= 0 || height <= 0) return;
      int n = width * height;
      IntBuffer src = buffer.order(ByteOrder.LITTLE_ENDIAN).asIntBuffer();
      if (src.remaining() < n) return;
      synchronized (this.lock) {
         int[] into;
         if (isPopup) {
            if (this.popup == null || this.popup.length < n) this.popup = new int[n];
            into = this.popup;
            this.popupW = width;
            this.popupH = height;
         } else {
            if (this.frame.length != n) this.frame = new int[n];
            into = this.frame;
            this.frameW = width;
            this.frameH = height;
         }
         src.get(0, into, 0, n);
         for (int i = 0; i < n; i++) {
            int p = into[i];
            // little-endian BGRA (0xAARRGGBB) -> RGBA bytes (0xAABBGGRR); pages are opaque
            into[i] = 0xFF000000 | (p & 0x0000FF00) | ((p >>> 16) & 0xFF) | ((p & 0xFF) << 16);
         }
         this.dirty = true;
      }
      if (!isPopup) this.painted = true;
   }

   @Override
   public void popup(boolean shown, Rectangle bounds) {
      synchronized (this.lock) {
         this.popupAt = shown && bounds != null ? new Rectangle(bounds) : null;
         if (!shown) this.popupW = this.popupH = 0;
         this.dirty = true;
      }
   }

   // ---- texture (render thread) ----

   /** The page as a texture (uploading the newest frame first), or null before Chromium painted anything. */
   @Nullable
   public Identifier texture() {
      long now = System.nanoTime();
      while (!this.retired.isEmpty() && now - (long)this.retired.peek()[1] > RETIRE_NANOS) {
         Minecraft.getInstance().getTextureManager().release((Identifier)this.retired.poll()[0]);
      }
      if (this.wantW != this.viewW || this.wantH != this.viewH) {
         if (now - this.lastResize > RESIZE_EVERY_NANOS) {
            this.viewW = this.wantW;
            this.viewH = this.wantH;
            this.lastResize = now;
            this.browser.resize(this.viewW, this.viewH);
         }
      }
      boolean upload = false;
      synchronized (this.lock) {
         if (this.dirty && this.frameW > 0 && this.frameH > 0) {
            if (this.texture == null || this.texture.w != this.frameW || this.texture.h != this.frameH) this.newTexture(this.frameW, this.frameH);
            NativeImage image = this.texture.getPixels();
            if (image != null) {
               IntBuffer dst = MemoryUtil.memIntBuffer(image.getPointer(), this.frameW * this.frameH);
               dst.put(0, this.frame, 0, this.frameW * this.frameH);
               Rectangle at = this.popupAt;
               if (at != null && this.popupW > 0 && this.popup != null) this.overlayPopup(dst, at);
               upload = true;
            }
            this.dirty = false;
         }
      }
      if (upload) this.texture.upload();
      return this.textureId;
   }

   private void overlayPopup(IntBuffer dst, Rectangle at) {
      int w = Math.min(this.popupW, at.width);
      int h = Math.min(this.popupH, at.height);
      for (int row = 0; row < h; row++) {
         int y = at.y + row;
         if (y < 0 || y >= this.frameH) continue;
         int from = Math.max(0, -at.x);
         int to = Math.min(w, this.frameW - at.x);
         if (to <= from) continue;
         dst.put(y * this.frameW + at.x + from, this.popup, row * this.popupW + from, to - from);
      }
   }

   private void newTexture(int w, int h) {
      if (this.textureId != null) this.retired.add(new Object[]{this.textureId, System.nanoTime()});
      this.texture = new Tex(new NativeImage(w, h, false), w, h);
      this.textureId = Identifier.fromNamespaceAndPath("specter-client", "web/view_" + nextTexture++);
      Minecraft.getInstance().getTextureManager().register(this.textureId, this.texture);
   }

   public int textureWidth() {
      return this.texture == null ? this.viewW : this.texture.w;
   }

   public int textureHeight() {
      return this.texture == null ? this.viewH : this.texture.h;
   }

   /** Asks for a new page size in pixels; applied a few times a second at most so dragging a corner stays smooth. */
   public void resize(int width, int height) {
      this.wantW = clampW(width, height);
      this.wantH = clampH(width, height);
   }

   private static int clampW(int w, int h) {
      double over = Math.sqrt(Math.max(1.0, (double)w * h / MAX_PIXELS));
      return Math.max(64, (int)(w / over));
   }

   private static int clampH(int w, int h) {
      double over = Math.sqrt(Math.max(1.0, (double)w * h / MAX_PIXELS));
      return Math.max(48, (int)(h / over));
   }

   /** Page pixels per window unit: the page is drawn stretched to the window while a resize is pending. */
   public int pageW() {
      return this.viewW;
   }

   public int pageH() {
      return this.viewH;
   }

   // ---- navigation ----

   /** Goes to what was typed in the address bar: a web address, or a Google search for anything else. */
   public void go(String typed) {
      String url = toUrl(typed);
      if (url != null) this.browser.loadURL(url);
   }

   @Nullable
   static String toUrl(String typed) {
      String t = typed == null ? "" : typed.strip();
      if (t.isEmpty()) return null;
      String lower = t.toLowerCase(Locale.ROOT);
      if (lower.startsWith("http://") || lower.startsWith("https://") || lower.startsWith("about:")) return t;
      // a single word with a dot and no spaces looks like an address (youtube.com, en.wikipedia.org/wiki/x)
      if (!t.contains(" ") && t.matches("^[\\w-]+(\\.[\\w-]+)+(:\\d+)?([/?#].*)?$")) {
         try {
            URI.create("https://" + t);
            return "https://" + t;
         } catch (IllegalArgumentException ignored) {
         }
      }
      return "https://www.google.com/search?q=" + URLEncoder.encode(t, StandardCharsets.UTF_8);
   }

   public void load(String url) {
      this.browser.loadURL(url);
   }

   public void back() {
      if (this.browser.canGoBack()) this.browser.goBack();
   }

   public void forward() {
      if (this.browser.canGoForward()) this.browser.goForward();
   }

   public void reloadOrStop() {
      if (this.loading) this.browser.stopLoad();
      else this.browser.reload();
   }

   public String url() {
      return this.url;
   }

   public String title() {
      return this.title;
   }

   public boolean loading() {
      return this.loading;
   }

   public boolean canBack() {
      return this.canBack;
   }

   public boolean canForward() {
      return this.canForward;
   }

   public boolean painted() {
      return this.painted;
   }

   public void frameRate(int fps) {
      this.browser.setWindowlessFrameRate(Math.clamp(fps, 1, 60));
   }

   /** Page zoom in percent (Chromium keeps zoom per website, so this is re-applied after every load). */
   public void zoom(double percent) {
      this.zoomPercent = percent;
      this.applyZoom();
   }

   void applyZoom() {
      // Chromium zoom level: 1.2^level = zoom factor. Setting it is safe from any thread (reading it is not).
      double level = Math.log(Math.max(0.25, this.zoomPercent / 100.0)) / Math.log(1.2);
      this.browser.setZoomLevel(level);
   }

   /** Mutes or unmutes every video and sound on the page. */
   public void muted(boolean mute) {
      this.browser.executeJavaScript(
         "document.querySelectorAll('video,audio').forEach(function(e){e.muted=" + mute + ";});", "", 0);
   }

   // ---- input ----

   public void focus(boolean on) {
      this.browser.setFocus(on);
   }

   public void mouseMove(int x, int y) {
      this.mouseX = x;
      this.mouseY = y;
      this.browser.mouse(new MouseEvent(SOURCE, this.buttons != 0 ? MouseEvent.MOUSE_DRAGGED : MouseEvent.MOUSE_MOVED,
         System.currentTimeMillis(), this.buttons | this.keyMods, x, y, x, y, 0, false, MouseEvent.NOBUTTON));
   }

   public void mouseExit() {
      if (this.mouseX < 0) return;
      this.browser.mouse(new MouseEvent(SOURCE, MouseEvent.MOUSE_EXITED, System.currentTimeMillis(), this.buttons,
         this.mouseX, this.mouseY, this.mouseX, this.mouseY, 0, false, MouseEvent.NOBUTTON));
      this.mouseX = this.mouseY = -1;
   }

   /** {@code mcButton} is Minecraft's button number (InputConstants.MOUSE_BUTTON_*). */
   public void mouseButton(int x, int y, int mcButton, boolean down, int mods) {
      int awt;
      int mask;
      if (mcButton == InputConstants.MOUSE_BUTTON_LEFT) {
         awt = MouseEvent.BUTTON1;
         mask = InputEvent.BUTTON1_DOWN_MASK;
      } else if (mcButton == InputConstants.MOUSE_BUTTON_RIGHT) {
         awt = MouseEvent.BUTTON3;
         mask = InputEvent.BUTTON3_DOWN_MASK;
      } else if (mcButton == InputConstants.MOUSE_BUTTON_MIDDLE) {
         awt = MouseEvent.BUTTON2;
         mask = InputEvent.BUTTON2_DOWN_MASK;
      } else {
         // mouse back/forward buttons: browser back/forward
         if (down && mcButton == 4) this.back();
         if (down && mcButton == 5) this.forward();
         return;
      }
      long now = System.currentTimeMillis();
      if (down) {
         boolean again = awt == this.lastPressButton && now - this.lastPress < 450L
            && Math.abs(x - this.lastPressX) <= 4 && Math.abs(y - this.lastPressY) <= 4;
         this.clicks = again ? this.clicks + 1 : 1;
         this.lastPress = now;
         this.lastPressX = x;
         this.lastPressY = y;
         this.lastPressButton = awt;
         this.buttons |= mask;
      } else {
         this.buttons &= ~mask;
      }
      this.keyMods = WebKeys.modifiers(mods);
      // pressed events carry the button that went down in the mask, released ones don't (like real AWT events)
      this.browser.mouse(new MouseEvent(SOURCE, down ? MouseEvent.MOUSE_PRESSED : MouseEvent.MOUSE_RELEASED, now,
         this.buttons | this.keyMods, x, y, x, y, Math.max(1, this.clicks), false, awt));
   }

   private int keyMods;

   public boolean buttonsDown() {
      return this.buttons != 0;
   }

   /** One wheel notch is about 1.0; {@code pixelsPerNotch} is how far a notch scrolls. */
   public void wheel(int x, int y, double vertical, double horizontal, double pixelsPerNotch, int mods) {
      int awtMods = WebKeys.modifiers(mods) & ~InputEvent.SHIFT_DOWN_MASK;
      // jcef.dll sends -rotation as Chromium's delta (Chromium: positive = up/left); with shift held it goes sideways
      if (vertical != 0.0) {
         int rotation = (int)Math.round(-vertical * pixelsPerNotch);
         if (rotation != 0) this.sendWheel(x, y, awtMods, rotation);
      }
      if (horizontal != 0.0) {
         int rotation = (int)Math.round(horizontal * pixelsPerNotch);
         if (rotation != 0) this.sendWheel(x, y, awtMods | InputEvent.SHIFT_DOWN_MASK, rotation);
      }
   }

   private void sendWheel(int x, int y, int mods, int rotation) {
      // block scroll: jcef.dll then uses the rotation as-is (unit scroll would multiply by the AWT scroll amount)
      this.browser.wheel(new MouseWheelEvent(SOURCE, MouseEvent.MOUSE_WHEEL, System.currentTimeMillis(), mods | this.buttons,
         x, y, x, y, 0, false, MouseWheelEvent.WHEEL_BLOCK_SCROLL, 1, rotation, rotation));
   }

   /** A key went down or up ({@code key} = Minecraft/SDL scancode, {@code mods} = Minecraft modifier bits). */
   public void key(int key, int mods, boolean down) {
      long scancode = WebKeys.scancode(key);
      if (scancode == 0L) return;
      int awtMods = WebKeys.modifiers(mods);
      this.keyMods = awtMods;
      this.browser.key(new WebKeys.ScanKey(SOURCE, down, awtMods, scancode));
      // Windows follows Enter's key-down with a '\r' character; pages submit forms on that
      if (down && (key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER)) this.typedChar('\r', awtMods);
   }

   /** A typed character (from Minecraft's text input). */
   public void typed(int codepoint) {
      for (char c : Character.toChars(codepoint)) this.typedChar(c, 0);
   }

   private void typedChar(char c, int awtMods) {
      if (c == KeyEvent.CHAR_UNDEFINED) return;
      this.browser.key(new KeyEvent(SOURCE, KeyEvent.KEY_TYPED, System.currentTimeMillis(), awtMods, KeyEvent.VK_UNDEFINED, c,
         KeyEvent.KEY_LOCATION_UNKNOWN));
   }

   // ---- lifetime ----

   boolean closed() {
      return this.closed;
   }

   /** Closes the page (stops its sound) and frees the texture. Render thread. */
   public void close() {
      if (this.closed) return;
      this.closed = true;
      try {
         this.browser.closeNow();
      } catch (Throwable ignored) {
      }
      WebEngine.closed(this);
      if (this.textureId != null) Minecraft.getInstance().getTextureManager().release(this.textureId);
      while (!this.retired.isEmpty()) Minecraft.getInstance().getTextureManager().release((Identifier)this.retired.poll()[0]);
      this.textureId = null;
      this.texture = null;
   }

   /** A linearly filtered, edge-clamped texture that remembers its size. */
   private static final class Tex extends DynamicTexture {
      final int w;
      final int h;

      Tex(NativeImage image, int w, int h) {
         super(() -> "specter-web-browse", image);
         this.w = w;
         this.h = h;
         this.sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
      }
   }
}
