package com.jfant.specter.modules;

import com.jfant.specter.SpecterClientAddon;
import com.jfant.specter.core.events.meteor.KeyInputEvent;
import com.jfant.specter.core.events.meteor.MouseClickEvent;
import com.jfant.specter.core.events.render.Render2DEvent;
import com.jfant.specter.core.events.world.TickEvent;
import com.jfant.specter.core.settings.BoolSetting;
import com.jfant.specter.core.settings.DoubleSetting;
import com.jfant.specter.core.settings.EnumSetting;
import com.jfant.specter.core.settings.IntSetting;
import com.jfant.specter.core.settings.KeybindSetting;
import com.jfant.specter.core.settings.Setting;
import com.jfant.specter.core.settings.SettingGroup;
import com.jfant.specter.core.settings.StringSetting;
import com.jfant.specter.core.systems.modules.Module;
import com.jfant.specter.core.utils.misc.Keybind;
import com.jfant.specter.core.utils.misc.input.KeyAction;
import com.jfant.specter.notify.Notifications;
import com.jfant.specter.render.CardText;
import com.jfant.specter.render.Corner;
import com.jfant.specter.render.PurpleCard;
import com.jfant.specter.web.WebEngine;
import com.jfant.specter.web.WebScreen;
import com.jfant.specter.web.WebView;
import com.mojang.blaze3d.platform.InputConstants;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;

/**
 * Web Browse: a real web browser (Chromium) in a window on your screen. Search Google, watch YouTube, anything. Drag it
 * into a corner and resize it; it stays there while you play. Press the use key (or click it with chat open) to use
 * it; Esc gives the mouse back to the game.
 */
public class WebBrowse extends Module {
   public static final int MIN_W = 160;
   public static final int MIN_H = 96;
   /** Space kept between the window and the screen edge when it snaps to a corner. */
   public static final int MARGIN = 4;
   private static final int SNAP = 14;

   private final SettingGroup sgOpen = this.settings.createGroup("Open");
   private final SettingGroup sgPage = this.settings.createGroup("Page");
   private final SettingGroup sgWindow = this.settings.createGroup("Window");

   private final Setting<Keybind> useKey = this.sgOpen
      .add(new KeybindSetting.Builder()
         .name("use-key")
         .description("Press to use the browser (click, type, scroll). Esc goes back to the game. You can also click the window with chat open.")
         .defaultValue(Keybind.fromKey(InputConstants.KEY_B))
         .build());
   private final Setting<String> homePage = this.sgPage
      .add(new StringSetting.Builder()
         .name("home-page")
         .description("The page the home button (and a fresh start) opens.")
         .defaultValue("https://www.google.com")
         .build());
   private final Setting<Boolean> rememberPage = this.sgPage
      .add(new BoolSetting.Builder()
         .name("remember-page")
         .description("Turning Web Browse back on opens the page you were on last.")
         .defaultValue(true)
         .build());
   private final Setting<String> lastPage = this.sgPage
      .add(new StringSetting.Builder()
         .name("last-page")
         .description("The page you were on last (remember-page).")
         .defaultValue("")
         .visible(() -> false)
         .build());
   private final Setting<Boolean> showWhilePlaying = this.sgOpen
      .add(new BoolSetting.Builder()
         .name("show-while-playing")
         .description("Keep the window in its corner while you play (videos keep playing either way).")
         .defaultValue(true)
         .build());
   private final Setting<Double> opacity = this.sgWindow
      .add(new DoubleSetting.Builder()
         .name("opacity")
         .description("How see-through the window is while you play. It is always solid while you use it.")
         .defaultValue(1.0)
         .range(0.2, 1.0)
         .sliderRange(0.2, 1.0)
         .build());
   private final Setting<Integer> zoom = this.sgPage
      .add(new IntSetting.Builder()
         .name("page-zoom")
         .description("Page zoom in percent. Lower fits more of a page in a small window.")
         .defaultValue(100)
         .range(30, 200)
         .sliderRange(30, 200)
         .build());
   private final Setting<Double> sharpness = this.sgWindow
      .add(new DoubleSetting.Builder()
         .name("sharpness")
         .description("1 draws the page at your screen's full resolution. Lower is blurrier but lighter on FPS.")
         .defaultValue(1.0)
         .range(0.4, 1.0)
         .sliderRange(0.4, 1.0)
         .build());
   private final Setting<Integer> frameRate = this.sgWindow
      .add(new IntSetting.Builder()
         .name("frame-rate")
         .description("How many times a second the page is redrawn (videos look smoothest at 30 or 60).")
         .defaultValue(30)
         .range(10, 60)
         .sliderRange(10, 60)
         .build());
   private final Setting<Integer> scrollSpeed = this.sgPage
      .add(new IntSetting.Builder()
         .name("scroll-speed")
         .description("How far one mouse-wheel notch scrolls a page, in pixels.")
         .defaultValue(100)
         .range(20, 400)
         .sliderRange(20, 400)
         .build());
   // where the window is: set by dragging it
   private final Setting<Corner> corner = this.sgWindow
      .add(new EnumSetting.Builder<Corner>()
         .name("corner")
         .description("The corner the window sits in. Set by dragging it.")
         .defaultValue(Corner.BottomRight)
         .visible(() -> false)
         .build());
   private final Setting<Integer> offsetX = this.sgWindow
      .add(new IntSetting.Builder().name("x-offset").description("Distance from the side of the screen. Set by dragging.").defaultValue(MARGIN).min(0)
         .visible(() -> false).build());
   private final Setting<Integer> offsetY = this.sgWindow
      .add(new IntSetting.Builder().name("y-offset").description("Distance from the top or bottom of the screen. Set by dragging.").defaultValue(MARGIN + 22)
         .min(0).visible(() -> false).build());
   private final Setting<Integer> width = this.sgWindow
      .add(new IntSetting.Builder().name("width").description("Window width. Set by dragging its edge.").defaultValue(300).min(MIN_W)
         .visible(() -> false).build());
   private final Setting<Integer> height = this.sgWindow
      .add(new IntSetting.Builder().name("height").description("Window height. Set by dragging its edge.").defaultValue(170).min(MIN_H)
         .visible(() -> false).build());

   @Nullable
   private WebView view;
   private Notifications.Notification setupNote;
   private int appliedFps = -1;
   private int appliedZoom = -1;

   public WebBrowse() {
      super(SpecterClientAddon.TOOLS, "web-browse",
         "A real web browser in a window you can drag into a corner and resize: search Google, watch YouTube, anything. Press the use key (B) to click and type in it, Esc to play again.");
   }

   @Override
   public void onActivate() {
      if (!WebEngine.supported()) {
         this.error("Web Browse only works on 64-bit Windows.");
         this.toggle();
         return;
      }
      if (!WebEngine.installed() && WebEngine.stage() != WebEngine.Stage.READY) {
         this.setupNote = Notifications.progress("Web Browse", "Downloading the browser (about 170 MB, only the first time)...");
      }
      WebEngine.start();
      // turned on with a key while playing: go straight to using it
      // (not at game start, when modules that were left on are switched back on before there is a world)
      if (this.mc.player != null && this.mc.gui.screen() == null) this.openScreen();
   }

   @Override
   public void onDeactivate() {
      if (this.mc.gui.screen() instanceof WebScreen) this.mc.gui.setScreen(null);
      this.closeView();
   }

   private void closeView() {
      if (this.view != null) {
         String url = this.view.url();
         if (url != null && url.startsWith("http")) this.lastPage.set(url);
         this.view.close();
         this.view = null;
      }
      this.appliedFps = -1;
      this.appliedZoom = -1;
   }

   /** The open page, opening it once Chromium is ready. Render thread. */
   @Nullable
   public WebView view() {
      if (this.view == null && this.isActive() && WebEngine.ready()) {
         String start = this.rememberPage.get() && !this.lastPage.get().isBlank() ? this.lastPage.get() : this.home();
         int[] px = this.pixelSize(this.rect());
         this.view = WebEngine.open(start, px[0], px[1], this.frameRate.get());
      }
      if (this.view != null) {
         if (this.appliedFps != this.frameRate.get()) {
            this.appliedFps = this.frameRate.get();
            this.view.frameRate(this.appliedFps);
         }
         if (this.appliedZoom != this.zoom.get()) {
            this.appliedZoom = this.zoom.get();
            this.view.zoom(this.appliedZoom);
         }
      }
      return this.view;
   }

   public String home() {
      String h = this.homePage.get().strip();
      return h.isEmpty() ? "https://www.google.com" : h.contains("://") ? h : "https://" + h;
   }

   public double scrollPixels() {
      return this.scrollSpeed.get();
   }

   public void openScreen() {
      if (!(this.mc.gui.screen() instanceof WebScreen)) this.mc.gui.setScreen(new WebScreen(this));
   }

   // ---- where the window is ----

   /** The page area in GUI units: {x, y, w, h}. */
   public float[] rect() {
      int sw = this.mc.getWindow().getGuiScaledWidth();
      int sh = this.mc.getWindow().getGuiScaledHeight();
      float w = Math.clamp(this.width.get(), Math.min(MIN_W, sw - 2 * MARGIN), Math.max(MIN_W, sw - 2 * MARGIN));
      float h = Math.clamp(this.height.get(), Math.min(MIN_H, sh - 2 * MARGIN), Math.max(MIN_H, sh - 2 * MARGIN));
      Corner c = this.corner.get();
      return new float[]{c.x(sw, w, this.offsetX.get()), c.y(sh, h, this.offsetY.get()), w, h};
   }

   /** Saves a dragged/resized window: it is kept relative to the nearest corner, snapping to the edge when close. */
   public void place(float x, float y, float w, float h) {
      int sw = this.mc.getWindow().getGuiScaledWidth();
      int sh = this.mc.getWindow().getGuiScaledHeight();
      boolean right = x + w / 2.0F > sw / 2.0F;
      boolean bottom = y + h / 2.0F > sh / 2.0F;
      int ox = Math.round(right ? sw - (x + w) : x);
      int oy = Math.round(bottom ? sh - (y + h) : y);
      if (ox < SNAP) ox = MARGIN;
      if (oy < SNAP) oy = MARGIN;
      this.corner.set(Corner.of(right, bottom));
      this.offsetX.set(Math.max(0, ox));
      this.offsetY.set(Math.max(0, oy));
      this.width.set(Math.max(MIN_W, Math.round(w)));
      this.height.set(Math.max(MIN_H, Math.round(h)));
   }

   /** Page size in pixels for a window: one page pixel per screen pixel at sharpness 1. */
   public int[] pixelSize(float[] r) {
      double scale = this.mc.getWindow().getGuiScale() * this.sharpness.get();
      return new int[]{Math.max(64, (int)Math.round(r[2] * scale)), Math.max(48, (int)Math.round(r[3] * scale))};
   }

   // ---- drawing ----

   @EventHandler
   private void onHud(Render2DEvent event) {
      if (this.mc.gui.screen() instanceof WebScreen) return;
      if (!this.showWhilePlaying.get() || this.mc.gui.hud.isHidden()) return;
      float alpha = this.opacity.get().floatValue();
      this.draw(event.graphics, this.rect(), alpha, false);
   }

   /** Draws the page (or what is happening before it can show) into {@code r}. */
   public void draw(GuiGraphicsExtractor ctx, float[] r, float alpha, boolean using) {
      int x = Math.round(r[0]);
      int y = Math.round(r[1]);
      int w = Math.round(r[2]);
      int h = Math.round(r[3]);
      WebView v = this.view();
      int frame = using ? 0xF0FF6EC7 : 0xC07F3FB2;
      int a = Math.round(alpha * 255.0F);
      PurpleCard.fillRounded(ctx, x - 2, y - 2, x + w + 2, y + h + 2, 3, 15, scaleAlpha(frame, alpha), scaleAlpha(frame, alpha));
      Identifier tex = null;
      if (v != null) {
         int[] px = this.pixelSize(r);
         v.resize(px[0], px[1]);
         tex = v.texture();
      }
      if (tex != null && v.painted()) {
         int tw = v.textureWidth();
         int th = v.textureHeight();
         ctx.blit(RenderPipelines.GUI_TEXTURED, tex, x, y, 0.0F, 0.0F, w, h, tw, th, tw, th, a << 24 | 0xFFFFFF);
      } else {
         ctx.fill(x, y, x + w, y + h, scaleAlpha(0xF0201030, alpha));
         String line = this.statusText();
         int textColor = scaleAlpha(0xFFE8D8FF, alpha);
         CardText.draw(ctx, CardText.fit(line, w - 8), x + (w - Math.min(CardText.width(line), w - 8)) / 2.0F, y + h / 2.0F - 4.0F, textColor, true);
         if (WebEngine.stage() == WebEngine.Stage.DOWNLOADING) {
            int bw = w - 24;
            ctx.fill(x + 12, y + h / 2 + 8, x + 12 + bw, y + h / 2 + 10, scaleAlpha(0x40FFFFFF, alpha));
            ctx.fill(x + 12, y + h / 2 + 8, x + 12 + Math.round(bw * WebEngine.progress()), y + h / 2 + 10, scaleAlpha(0xFFFF6EC7, alpha));
         }
      }
      if (v != null && v.loading()) {
         // thin moving bar along the top while a page loads
         long t = System.currentTimeMillis() % 1200L;
         int bar = Math.max(20, w / 4);
         int from = x + (int)((w + bar) * t / 1200L) - bar;
         ctx.fill(Math.max(x, from), y, Math.min(x + w, from + bar), y + 1, scaleAlpha(0xFFFF6EC7, alpha));
      }
   }

   private String statusText() {
      return switch (WebEngine.stage()) {
         case IDLE -> "Starting the browser...";
         case DOWNLOADING -> "Downloading the browser... " + Math.round(WebEngine.progress() * 100.0F) + "%";
         case UNPACKING -> "Unpacking the browser...";
         case STARTING -> "Starting the browser...";
         case READY -> "Loading...";
         case FAILED -> "Couldn't start: " + WebEngine.problem();
      };
   }

   private static int scaleAlpha(int argb, float alpha) {
      int a = Math.round((argb >>> 24) * alpha);
      return a << 24 | argb & 0xFFFFFF;
   }

   // ---- input while playing ----

   @EventHandler
   private void onTick(TickEvent.Post event) {
      WebEngine.Stage stage = WebEngine.stage();
      if (this.setupNote != null) {
         switch (stage) {
            case DOWNLOADING -> this.setupNote.progress(WebEngine.progress() * 0.9);
            case UNPACKING -> this.setupNote.text("Unpacking...").progress(0.95);
            case READY -> {
               this.setupNote.finish(Notifications.Kind.SUCCESS, "Ready. Press " + this.useKey.get() + " to use it, Esc to play.");
               this.setupNote = null;
            }
            case FAILED -> {
               this.setupNote.finish(Notifications.Kind.ERROR, WebEngine.problem());
               this.setupNote = null;
            }
            default -> {
            }
         }
      }
      // keep the page you're on, so it reopens even if the game is closed with Web Browse still on
      if (this.view != null && this.rememberPage.get()) {
         String url = this.view.url();
         if (url != null && url.startsWith("http") && !url.equals(this.lastPage.get())) this.lastPage.set(url);
      }
   }

   @EventHandler
   private void onKey(KeyInputEvent event) {
      if (event.action == KeyAction.Press && this.mc.gui.screen() == null && this.useKey.get().isSet() && this.useKey.get().matches(event.input)) {
         this.openScreen();
      }
   }

   @EventHandler
   private void onClick(MouseClickEvent event) {
      if (event.action != KeyAction.Press || !(this.mc.gui.screen() instanceof ChatScreen)) return;
      if (event.button() != InputConstants.MOUSE_BUTTON_LEFT || !this.showWhilePlaying.get()) return;
      double mx = this.mc.mouseHandler.getScaledXPos(this.mc.getWindow());
      double my = this.mc.mouseHandler.getScaledYPos(this.mc.getWindow());
      float[] r = this.rect();
      if (mx >= r[0] && mx < r[0] + r[2] && my >= r[1] && my < r[1] + r[3]) {
         this.openScreen();
         event.setCancelled(true);
      }
   }
}
