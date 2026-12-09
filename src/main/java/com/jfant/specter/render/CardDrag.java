package com.jfant.specter.render;

import com.mojang.blaze3d.platform.InputConstants;
import com.jfant.specter.core.utils.misc.input.Input;
import com.jfant.specter.core.SpecterCore;
import com.jfant.specter.core.settings.Setting;
import com.jfant.specter.core.systems.hud.screens.HudEditorScreen;
import com.mojang.blaze3d.platform.Window;
import net.minecraft.client.gui.screens.ChatScreen;

public final class CardDrag {
   private static CardDrag holding;
   private static final float CENTER_SNAP = 0.0625F;
   private final CardSpot owner;
   private boolean dragging;
   private boolean wasDown;
   private boolean taken;
   private float grabX;
   private float grabY;
   /** Snap card edges and centres to the screen and to other cards while dragging (HUD editor toggle). */
   public static boolean snap = true;
   /** Grid overlay in the HUD editor; when on, cards also snap to it (every 10 px). */
   public static boolean grid = false;
   /** While true no card starts or continues a drag (the HUD editor is resizing one). */
   public static boolean hold = false;
   /** The snap guides of the drag in progress (gui pixels), NaN when an axis is not snapped. */
   public static float guideX = Float.NaN;
   public static float guideY = Float.NaN;

   CardDrag(CardSpot owner) {
      this.owner = owner;
   }

   static CardSpot dragged() {
      return holding != null && holding.dragging ? holding.owner : null;
   }

   /**
    * Best snap along one axis: the card's start, middle and end lines against the screen edges (inset by the HUD
    * border), the screen middle and the lines of every other live card. Returns {shift, guide line or NaN}.
    */
   private static final float[] RECT = new float[4];
   private static final float[] MINE = new float[3];
   private static final float[] LINES = new float[3];
   private static float snapShift;
   private static float snapGuide;

   private void snapAxis(float start, float size, int screen, int border, int range, boolean horizontal) {
      float best = range + 1;
      float shift = 0.0F;
      float guide = Float.NaN;
      float[] mine = MINE;
      mine[0] = start;
      mine[1] = start + size / 2.0F;
      mine[2] = start + size;
      float[] targets = LINES;
      targets[0] = border;
      targets[1] = screen / 2.0F;
      targets[2] = screen - border;
      for (int i = 0; i < 3; i++) {
         for (float t : targets) {
            float d = t - mine[i];
            if (Math.abs(d) < Math.abs(best)) {
               best = d;
               shift = d;
               guide = t;
            }
         }
      }

      for (CardSpot other : CardSpot.all()) {
         if (other == this.owner) continue;
         float[] r = RECT;
         if (!CardLayout.liveRect(other, r)) continue;
         float o = horizontal ? r[0] : r[1];
         float s = horizontal ? r[2] : r[3];
         for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 3; j++) {
               float t = o + s * j / 2.0F;
               float d = t - mine[i];
               if (Math.abs(d) < Math.abs(best)) {
                  best = d;
                  shift = d;
                  guide = t;
               }
            }
         }
      }

      boolean hit = Math.abs(best) <= range;
      snapShift = hit ? shift : 0.0F;
      snapGuide = hit ? guide : Float.NaN;
   }

   public void update(Setting<Corner> corner, Setting<Integer> offsetX, Setting<Integer> offsetY, float x, float y, float width, float height) {
      Window window = SpecterCore.mc.getWindow();
      boolean down = !hold
         && (SpecterCore.mc.gui.screen() instanceof ChatScreen || SpecterCore.mc.gui.screen() instanceof HudEditorScreen)
         && Input.isButtonPressed(InputConstants.MOUSE_BUTTON_LEFT);
      boolean pressed = down && !this.wasDown;
      this.wasDown = down;
      if (!down) {
         if (holding == this) {
            guideX = Float.NaN;
            guideY = Float.NaN;
         }

         this.dragging = false;
         this.taken = false;
         if (holding == this) {
            holding = null;
         }
      } else {
         float mouseX = (float)SpecterCore.mc.mouseHandler.getScaledXPos(window);
         float mouseY = (float)SpecterCore.mc.mouseHandler.getScaledYPos(window);
         if (!this.dragging) {
            if (this.taken || !pressed || mouseX < x || mouseX > x + width || mouseY < y || mouseY > y + height) {
               return;
            }

            if (this.owner.click(mouseX - x, mouseY - y)) {
               this.taken = true;
               if (holding != null) {
                  holding.dragging = false;
                  holding = null;
               }

               return;
            }

            this.dragging = true;
            holding = this;
            this.grabX = mouseX - x;
            this.grabY = mouseY - y;
         }

         if (holding != this) {
            this.dragging = false;
         } else {
            int screenWidth = window.getGuiScaledWidth();
            int screenHeight = window.getGuiScaledHeight();
            float left = Math.clamp(mouseX - this.grabX, 0.0F, Math.max(0.0F, screenWidth - width));
            float top = Math.clamp(mouseY - this.grabY, 0.0F, Math.max(0.0F, screenHeight - height));
            boolean alt = Input.isKeyPressed(InputConstants.KEY_LALT) || Input.isKeyPressed(InputConstants.KEY_RALT);
            guideX = Float.NaN;
            guideY = Float.NaN;
            float snappedX = left;
            float snappedY = top;
            if (snap && !alt) {
               com.jfant.specter.core.systems.hud.Hud hud = com.jfant.specter.core.systems.hud.Hud.get();
               int range = hud == null ? 10 : hud.snappingRange.get();
               int border = hud == null ? 4 : hud.border.get();
               this.snapAxis(left, width, screenWidth, border, range, true);
               left = Math.clamp(left + snapShift, 0.0F, Math.max(0.0F, screenWidth - width));
               guideX = snapGuide;
               this.snapAxis(top, height, screenHeight, border, range, false);
               top = Math.clamp(top + snapShift, 0.0F, Math.max(0.0F, screenHeight - height));
               guideY = snapGuide;
               if (grid && SpecterCore.mc.gui.screen() instanceof HudEditorScreen) {
                  if (Float.isNaN(guideX)) left = Math.clamp(Math.round(left / 10.0F) * 10.0F, 0.0F, Math.max(0.0F, screenWidth - width));
                  if (Float.isNaN(guideY)) top = Math.clamp(Math.round(top / 10.0F) * 10.0F, 0.0F, Math.max(0.0F, screenHeight - height));
               }

               snappedX = left;
               snappedY = top;
            }

            float[] free = CardLayout.free(this.owner, left, top, width, height);
            left = free[0];
            top = free[1];
            if (Math.abs(left - snappedX) > 0.5F) guideX = Float.NaN;
            if (Math.abs(top - snappedY) > 0.5F) guideY = Float.NaN;
            float middleX = left + width / 2.0F;
            float screenMiddle = screenWidth / 2.0F;
            boolean bottom = top + height / 2.0F > screenHeight / 2.0F;
            boolean centered = Math.abs(middleX - screenMiddle) <= screenWidth * 0.0625F;
            Corner pin = centered ? Corner.centered(bottom) : Corner.of(middleX > screenMiddle, bottom);
            if (corner.get() != pin) {
               corner.set(pin);
            }

            offsetX.set(Math.round(centered ? left - (screenWidth - width) / 2.0F : (pin.right ? screenWidth - width - left : left)));
            offsetY.set(Math.round(pin.bottom ? screenHeight - height - top : top));
         }
      }
   }
}
