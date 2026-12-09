package org.cef.browser;

import java.awt.Component;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.awt.image.BufferedImage;
import java.nio.ByteBuffer;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import org.cef.CefBrowserSettings;
import org.cef.CefClient;
import org.cef.callback.CefDragData;
import org.cef.handler.CefRenderHandler;
import org.cef.handler.CefScreenInfo;

/**
 * The Chromium browser behind Specter's Web Browse module. It renders offscreen: Chromium hands every finished frame
 * to {@link Painter#paint} as a BGRA pixel buffer, and Specter uploads that to a Minecraft texture.
 * <p>
 * JCEF's own offscreen browser (CefBrowserOsr) draws through JOGL into an AWT canvas, which a Minecraft window doesn't
 * have, so this replaces it. It lives in {@code org.cef.browser} only because JCEF's base class (CefBrowser_N) and its
 * input methods are package-private / protected.
 */
public final class SpecterOsrBrowser extends CefBrowser_N implements CefRenderHandler {
   /** Receives frames on Chromium's UI thread. The buffer is only valid during the call. */
   public interface Painter {
      void paint(boolean popup, ByteBuffer buffer, int width, int height);

      /** A dropdown (a {@code <select>} list) opened at {@code bounds} in view pixels, or closed ({@code shown} false). */
      void popup(boolean shown, Rectangle bounds);
   }

   private final Painter painter;
   private volatile Rectangle view = new Rectangle(0, 0, 1, 1);

   public SpecterOsrBrowser(CefClient client, String url, CefBrowserSettings settings, Painter painter) {
      super(client, url, null, null, null, settings);
      this.painter = painter;
   }

   @Override
   public void createImmediately() {
      // window handle 0 + offscreen = windowless browser, exactly how CefBrowserOsr creates its native browser
      this.createBrowser(this.getClient(), 0L, this.getUrl(), true, false, null, this.getRequestContext());
   }

   /** The page size in pixels. */
   public void resize(int width, int height) {
      this.view = new Rectangle(0, 0, Math.max(1, width), Math.max(1, height));
      this.wasResized(this.view.width, this.view.height);
   }

   public void key(KeyEvent event) {
      this.sendKeyEvent(event);
   }

   public void mouse(MouseEvent event) {
      this.sendMouseEvent(event);
   }

   public void wheel(MouseWheelEvent event) {
      this.sendMouseWheelEvent(event);
   }

   public void closeNow() {
      this.setCloseAllowed();
      this.close(true);
   }

   @Override
   public synchronized boolean doClose() {
      // the base class looks for an AWT window to close; there is none, so just let Chromium close
      return false;
   }

   @Override
   public Component getUIComponent() {
      return null;
   }

   @Override
   public CefRenderHandler getRenderHandler() {
      return this;
   }

   @Override
   protected CefBrowser_N createDevToolsBrowser(CefClient client, String url, CefRequestContext context, CefBrowser_N parent, Point inspectAt) {
      return null;
   }

   @Override
   public CompletableFuture<BufferedImage> createScreenshot(boolean nativeResolution) {
      return CompletableFuture.failedFuture(new UnsupportedOperationException("Web Browse has no screenshots"));
   }

   @Override
   public Rectangle getViewRect(CefBrowser browser) {
      return this.view;
   }

   @Override
   public boolean getScreenInfo(CefBrowser browser, CefScreenInfo screenInfo) {
      Rectangle r = this.view;
      screenInfo.Set(1.0, 32, 8, false, r, r);
      return true;
   }

   @Override
   public Point getScreenPoint(CefBrowser browser, Point viewPoint) {
      return new Point(viewPoint);
   }

   @Override
   public void onPopupShow(CefBrowser browser, boolean show) {
      if (!show) this.painter.popup(false, null);
   }

   @Override
   public void onPopupSize(CefBrowser browser, Rectangle size) {
      this.painter.popup(true, size);
   }

   @Override
   public void onPaint(CefBrowser browser, boolean popup, Rectangle[] dirtyRects, ByteBuffer buffer, int width, int height) {
      this.painter.paint(popup, buffer, width, height);
   }

   @Override
   public void addOnPaintListener(Consumer<CefPaintEvent> listener) {
   }

   @Override
   public void setOnPaintListener(Consumer<CefPaintEvent> listener) {
   }

   @Override
   public void removeOnPaintListener(Consumer<CefPaintEvent> listener) {
   }

   @Override
   public boolean onCursorChange(CefBrowser browser, int cursorType) {
      return true;
   }

   @Override
   public boolean startDragging(CefBrowser browser, CefDragData dragData, int mask, int x, int y) {
      // no drag and drop out of the page; returning false makes Chromium cancel the drag
      return false;
   }

   @Override
   public void updateDragCursor(CefBrowser browser, int operation) {
   }
}
