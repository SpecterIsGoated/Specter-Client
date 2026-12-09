package com.jfant.specter.core.systems.hud.screens;

import com.jfant.specter.gui.theme.Pal;
import com.mojang.blaze3d.platform.InputConstants;
import com.jfant.specter.core.SpecterCore;
import com.jfant.specter.core.gui.GuiTheme;
import com.jfant.specter.core.gui.WidgetScreen;
import com.jfant.specter.core.gui.tabs.builtin.HudTab;
import com.jfant.specter.core.renderer.Renderer2D;
import com.jfant.specter.core.systems.hud.Hud;
import com.jfant.specter.core.systems.hud.HudElement;
import com.jfant.specter.core.systems.hud.HudRenderer;
import com.jfant.specter.core.utils.Utils;
import com.jfant.specter.core.utils.misc.input.Input;
import com.jfant.specter.core.utils.other.Snapper;
import com.jfant.specter.core.utils.render.color.Color;
import com.jfant.specter.gui.screen.HudAddPanel;
import com.jfant.specter.gui.screen.HudElementPanel;
import com.jfant.specter.render.CardLayout;
import com.jfant.specter.render.CardSpot;
import com.jfant.specter.render.CardText;
import com.jfant.specter.render.PurpleCard;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.util.Mth;

public class HudEditorScreen extends WidgetScreen implements Snapper.Container {
   // theme colours, refreshed every frame (Meteor's renderer takes Color objects)
   private final Color splitLinesColor = new Color();
   private final Color inactiveBg = new Color();
   private final Color inactiveOl = new Color();
   private final Color hoverBg = new Color();
   private final Color hoverOl = new Color();
   private final Color selectionBg = new Color();
   private final Color selectionOl = new Color();
   private static final String[] TOOLBAR = new String[]{"+ Add", "Snap", "Grid", "Style", "HUD Settings", "Done"};
   private static final String[] STYLE_LABELS = styleLabels();
   private static final float[] RECT = new float[4];
   // resizing the selected card by a corner handle
   private CardSpot resizing;
   private float anchorX;
   private float anchorY;
   private int dirX;
   private int dirY;
   private float startW;
   private float startH;
   private double startScale;
   // name chip text, rebuilt only when what it shows changes
   private CardSpot chipFor;
   private long chipKey = Long.MIN_VALUE;
   private String chipText = "";

   private static String[] styleLabels() {
      com.jfant.specter.gui.theme.Param.HudStyle[] all = com.jfant.specter.gui.theme.Param.HudStyle.values();
      String[] out = new String[all.length];
      for (int i = 0; i < all.length; i++) out[i] = "Style: " + all[i].name();
      return out;
   }
   private final int[][] tools = new int[TOOLBAR.length][4];
   private int pressedTool = -1;
   /** The card picked with a click: outline, handles, a name chip; arrows, R, S, Delete and the wheel act on it. */
   private CardSpot selectedCard;
   private int cardX;
   private int cardY;
   private int cardW;
   private int cardH;
   private int buttonX;
   private int buttonY;
   private int buttonW;
   private int buttonH;
   private boolean cardPressed;
   private CardSpot heldCard;
   private final Hud hud;
   private final Snapper snapper;
   private Snapper.Element selectionSnapBox;
   private int lastMouseX;
   private int lastMouseY;
   private boolean pressed;
   private int clickX;
   private int clickY;
   private final List<HudElement> selection = new ArrayList<>();
   private boolean moved;
   private boolean dragging;
   private HudElement addedHoveredToSelectionWhenClickedElement;
   private double splitLinesAnimation;

   public HudEditorScreen(GuiTheme theme) {
      super(theme, "Hud Editor");
      this.hud = Hud.get();
      this.snapper = new Snapper(this);
   }

   @Override
   public void initWidgets() {
   }

   @Override
   public boolean mouseClicked(MouseButtonEvent click, boolean doubled) {
      double s = SpecterCore.mc.getWindow().getGuiScale();
      int tool = this.toolAt(click.x(), click.y());
      if (tool < 0 && click.button() == InputConstants.MOUSE_BUTTON_LEFT && this.grabHandle(click.x(), click.y())) {
         return true;
      } else if (tool >= 0) {
         this.cardPressed = true;
         this.pressedTool = tool;
         return true;
      } else if (this.inCard(click.x(), click.y())) {
         return true;
      } else {
         CardSpot card = CardLayout.at(click.x(), click.y());
         if (card != null) {
            this.heldCard = card;
            this.selectedCard = card;
            return true;
         } else {
            this.selectedCard = null;
            double mouseX = click.x();
            double mouseY = click.y();
            mouseX *= s;
            mouseY *= s;
            if (click.button() == InputConstants.MOUSE_BUTTON_LEFT) {
               this.pressed = true;
               this.selectionSnapBox = null;
               HudElement hovered = this.getHovered((int)mouseX, (int)mouseY);
               this.dragging = hovered != null;
               if (this.dragging) {
                  if (!this.selection.contains(hovered)) {
                     this.selection.clear();
                     this.selection.add(hovered);
                     this.addedHoveredToSelectionWhenClickedElement = hovered;
                  }
               } else {
                  this.selection.clear();
               }

               this.clickX = (int)mouseX;
               this.clickY = (int)mouseY;
            }

            return false;
         }
      }
   }

   @Override
   public void mouseMoved(double mouseX, double mouseY) {
      double s = SpecterCore.mc.getWindow().getGuiScale();
      mouseX *= s;
      mouseY *= s;
      if (this.dragging && !this.selection.isEmpty()) {
         if (this.selectionSnapBox == null) {
            this.selectionSnapBox = new HudEditorScreen.SelectionBox();
         }

         this.snapper.move(this.selectionSnapBox, (int)mouseX - this.lastMouseX, (int)mouseY - this.lastMouseY);
      }

      if (this.pressed) {
         this.moved = true;
      }

      this.lastMouseX = (int)mouseX;
      this.lastMouseY = (int)mouseY;
   }

   @Override
   public boolean mouseReleased(MouseButtonEvent click) {
      if (this.resizing != null) {
         this.endResize();
         return true;
      } else if (this.cardPressed) {
         this.cardPressed = false;
         int tool = this.toolAt(click.x(), click.y());
         if (click.button() == InputConstants.MOUSE_BUTTON_LEFT && tool >= 0 && tool == this.pressedTool) {
            this.useTool(tool);
         }

         this.pressedTool = -1;
         return true;
      } else if (this.heldCard != null) {
         CardSpot card = this.heldCard;
         this.heldCard = null;
         if (click.button() == InputConstants.MOUSE_BUTTON_RIGHT && CardLayout.at(click.x(), click.y()) == card) {
            SpecterCore.mc.gui.setScreen(HudElementPanel.of(this, card));
         }

         return true;
      } else {
         double s = SpecterCore.mc.getWindow().getGuiScale();
         double mouseX = click.x();
         double mouseY = click.y();
         mouseX *= s;
         mouseY *= s;
         if (click.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            this.pressed = false;
         }

         if (this.addedHoveredToSelectionWhenClickedElement != null) {
            this.selection.remove(this.addedHoveredToSelectionWhenClickedElement);
            this.addedHoveredToSelectionWhenClickedElement = null;
         }

         if (this.moved) {
            if (click.button() == InputConstants.MOUSE_BUTTON_LEFT && !this.dragging) {
               this.fillSelection((int)mouseX, (int)mouseY);
            }
         } else if (click.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            HudElement hovered = this.getHovered((int)mouseX, (int)mouseY);
            if (hovered != null) {
               hovered.toggle();
            }
         } else if (click.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
            HudElement hovered = this.getHovered((int)mouseX, (int)mouseY);
            if (hovered != null) {
               SpecterCore.mc.gui.setScreen(HudElementPanel.of(this, hovered));
            } else {
               SpecterCore.mc.gui.setScreen(new HudAddPanel(this, this.lastMouseX, this.lastMouseY));
            }
         }

         if (click.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            this.snapper.unsnap();
            this.moved = this.dragging = false;
         }

         return false;
      }
   }

   @Override
   public boolean keyPressed(KeyEvent input) {
      if (!this.pressed && this.selectedCard != null && this.cardKey(input)) {
         return true;
      }

      if (!this.pressed) {
         if (input.key() == InputConstants.KEY_RETURN || input.key() == InputConstants.KEY_NUMPADENTER) {
            HudElement hovered = this.getHovered(this.lastMouseX, this.lastMouseY);
            if (hovered != null) {
               hovered.toggle();
            }
         } else if (input.key() == InputConstants.KEY_DELETE) {
            HudElement hovered = this.getHovered(this.lastMouseX, this.lastMouseY);
            double s = SpecterCore.mc.getWindow().getGuiScale();
            CardSpot card = CardLayout.at(this.lastMouseX / s, this.lastMouseY / s);
            if (card != null) {
               if (card.owner().isActive()) {
                  card.owner().toggle();
               }
            } else if (hovered != null) {
               hovered.remove();
            } else {
               for (HudElement element : this.selection) {
                  element.remove();
               }

               this.selection.clear();
            }
         } else if (!this.selection.isEmpty()) {
            int pixels = !Input.isKeyPressed(InputConstants.KEY_LCONTROL) && !Input.isKeyPressed(InputConstants.KEY_RCONTROL) ? 1 : 10;
            int dx = 0;
            int dy = 0;
            switch (input.key()) {
               case 262:
                  dx = pixels;
                  break;
               case 263:
                  dx = -pixels;
                  break;
               case 264:
                  dy = pixels;
                  break;
               case 265:
                  dy = -pixels;
            }

            for (HudElement element : this.selection) {
               element.move(dx, dy);
            }
         }
      }

      return super.keyPressed(input);
   }

   /** Keys for the selected card. True when used. */
   private boolean cardKey(KeyEvent input) {
      CardSpot card = this.selectedCard;
      boolean shift = (input.modifiers() & InputConstants.MOD_SHIFT) != 0;
      int step = shift ? 10 : 1;
      switch (input.key()) {
         case InputConstants.KEY_LEFT -> card.nudge(-step, 0);
         case InputConstants.KEY_RIGHT -> card.nudge(step, 0);
         case InputConstants.KEY_UP -> card.nudge(0, -step);
         case InputConstants.KEY_DOWN -> card.nudge(0, step);
         case InputConstants.KEY_DELETE -> {
            if (card.owner().isActive()) card.owner().toggle();
            this.selectedCard = null;
         }
         case InputConstants.KEY_R -> {
            card.resetPlace();
            if (card.owner().settings.get("scale") instanceof com.jfant.specter.core.settings.Setting<?> s) s.reset();
         }
         case InputConstants.KEY_S -> {
            com.jfant.specter.render.HudCards.CardStyle[] all = com.jfant.specter.render.HudCards.CardStyle.values();
            card.cardStyle(all[(card.cardStyle().ordinal() + 1) % all.length]);
         }
         case InputConstants.KEY_ESCAPE -> this.selectedCard = null;
         default -> {
            return false;
         }
      }

      return true;
   }

   @Override
   public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
      CardSpot card = this.selectedCard;
      if (card != null && CardLayout.at(mouseX, mouseY) == card
         && card.owner().settings.get("scale") instanceof com.jfant.specter.core.settings.DoubleSetting scale) {
         double step = Input.isKeyPressed(InputConstants.KEY_LSHIFT) ? 0.01 : 0.05;
         double next = Math.round((scale.get() + Math.signum(verticalAmount) * step) * 100.0) / 100.0;
         scale.set(Math.clamp(next, 0.25, 2.0));
         return true;
      }

      return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
   }

   private int toolAt(double x, double y) {
      for (int i = 0; i < this.tools.length; i++) {
         int[] t = this.tools[i];
         if (x >= t[0] && x < t[0] + t[2] && y >= t[1] && y < t[1] + t[3]) return i;
      }

      return -1;
   }

   private void useTool(int i) {
      switch (i) {
         case 0 -> {
            // HudAddPanel takes physical pixels, like the right-click on empty space
            int s = SpecterCore.mc.getWindow().getGuiScale();
            SpecterCore.mc.gui.setScreen(new HudAddPanel(this, this.width / 2 * s, this.height / 3 * s));
         }
         case 1 -> com.jfant.specter.render.CardDrag.snap = !com.jfant.specter.render.CardDrag.snap;
         case 2 -> com.jfant.specter.render.CardDrag.grid = !com.jfant.specter.render.CardDrag.grid;
         case 3 -> {
            com.jfant.specter.gui.theme.Param.HudStyle[] all = com.jfant.specter.gui.theme.Param.HudStyle.values();
            com.jfant.specter.gui.theme.Themes.tweak(com.jfant.specter.gui.theme.Param.HUD_STYLE, (Pal.hudStyle.ordinal() + 1) % all.length);
         }
         case 4 -> SpecterCore.mc.gui.setScreen(HudElementPanel.global(this));
         default -> this.onClose();
      }
   }

   private String toolLabel(int i) {
      return switch (i) {
         case 1 -> com.jfant.specter.render.CardDrag.snap ? "Snap: on" : "Snap: off";
         case 2 -> com.jfant.specter.render.CardDrag.grid ? "Grid: on" : "Grid: off";
         case 3 -> STYLE_LABELS[Pal.hudStyle.ordinal()];
         default -> TOOLBAR[i];
      };
   }

   /** Starts a resize when the press is on a corner handle of the selected card. */
   private boolean grabHandle(double mx, double my) {
      CardSpot card = this.selectedCard;
      if (card == null || !CardLayout.liveRect(card, RECT)) return false;
      if (!(card.owner().settings.get("scale") instanceof com.jfant.specter.core.settings.DoubleSetting scale)) return false;
      float x1 = (float)Math.floor(RECT[0]) - 1;
      float y1 = (float)Math.floor(RECT[1]) - 1;
      float x2 = (float)Math.ceil(RECT[0] + RECT[2]) + 1;
      float y2 = (float)Math.ceil(RECT[1] + RECT[3]) + 1;
      for (int corner = 0; corner < 4; corner++) {
         boolean right = (corner & 1) != 0;
         boolean bottom = (corner & 2) != 0;
         float hx = right ? x2 : x1;
         float hy = bottom ? y2 : y1;
         if (Math.abs(mx - hx) <= 3.5 && Math.abs(my - hy) <= 3.5) {
            this.resizing = card;
            this.dirX = right ? 1 : -1;
            this.dirY = bottom ? 1 : -1;
            this.anchorX = right ? RECT[0] : RECT[0] + RECT[2];
            this.anchorY = bottom ? RECT[1] : RECT[1] + RECT[3];
            this.startW = Math.max(1.0F, RECT[2]);
            this.startH = Math.max(1.0F, RECT[3]);
            this.startScale = scale.get();
            com.jfant.specter.render.CardDrag.hold = true;
            return true;
         }
      }

      return false;
   }

   /** Scales uniformly around the opposite corner, in steps of 0.01 (Shift: 0.05). */
   private void resizeTick(double mx, double my) {
      CardSpot card = this.resizing;
      if (!Input.isButtonPressed(InputConstants.MOUSE_BUTTON_LEFT)) {
         this.endResize();
         return;
      }

      if (!(card.owner().settings.get("scale") instanceof com.jfant.specter.core.settings.DoubleSetting scale)) return;
      double vx = (mx - this.anchorX) * this.dirX;
      double vy = (my - this.anchorY) * this.dirY;
      double f = (vx * this.startW + vy * this.startH) / (this.startW * this.startW + this.startH * this.startH);
      double step = Input.isKeyPressed(InputConstants.KEY_LSHIFT) || Input.isKeyPressed(InputConstants.KEY_RSHIFT) ? 0.05 : 0.01;
      double next = Math.clamp(Math.round(this.startScale * f / step) * step, 0.25, 2.0);
      next = Math.round(next * 100.0) / 100.0;
      if (Math.abs(next - scale.get()) > 1e-6) scale.set(next);
      float k = (float)(next / this.startScale);
      float w = this.startW * k;
      float h = this.startH * k;
      card.moveTo(this.dirX > 0 ? this.anchorX : this.anchorX - w, this.dirY > 0 ? this.anchorY : this.anchorY - h);
   }

   private void endResize() {
      this.resizing = null;
      com.jfant.specter.render.CardDrag.hold = false;
   }

   private void grid(GuiGraphicsExtractor ctx, int screenW, int screenH) {
      int faint = Pal.a(Pal.divider, 0x16);
      int strong = Pal.a(Pal.divider, 0x3A);
      for (int x = 0; x < screenW; x += 10) ctx.fill(x, 0, x + 1, screenH, x % 50 == 0 ? strong : faint);
      for (int y = 0; y < screenH; y += 10) ctx.fill(0, y, screenW, y + 1, y % 50 == 0 ? strong : faint);
   }

   @Override
   public void removed() {
      this.endResize();
      super.removed();
   }

   private void themeColors() {
      setColor(this.splitLinesColor, Pal.a(Pal.accent, 0x5A));
      setColor(this.inactiveBg, Pal.a(Pal.danger, 0x2D));
      setColor(this.inactiveOl, Pal.a(Pal.danger, 0xBE));
      setColor(this.hoverBg, Pal.a(Pal.accent, 0x24));
      setColor(this.hoverOl, Pal.a(Pal.accent, 0xEB));
      setColor(this.selectionBg, Pal.a(Pal.accent2, 0x26));
      setColor(this.selectionOl, Pal.a(Pal.accent2, 0xC8));
   }

   private static void setColor(Color c, int argb) {
      c.r = argb >> 16 & 255;
      c.g = argb >> 8 & 255;
      c.b = argb & 255;
      c.a = argb >>> 24;
   }

   private void fillSelection(int mouseX, int mouseY) {
      int x1 = Math.min(this.clickX, mouseX);
      int x2 = Math.max(this.clickX, mouseX);
      int y1 = Math.min(this.clickY, mouseY);
      int y2 = Math.max(this.clickY, mouseY);

      for (HudElement e : this.hud) {
         if (e.getX() <= x2 && e.getX2() >= x1 && e.getY() <= y2 && e.getY2() >= y1) {
            this.selection.add(e);
         }
      }
   }

   @Override
   public Iterable<Snapper.Element> getElements() {
      return () -> new Iterator<Snapper.Element>() {
         private final Iterator<HudElement> it = HudEditorScreen.this.hud.iterator();

         @Override
         public boolean hasNext() {
            return this.it.hasNext();
         }

         public Snapper.Element next() {
            return this.it.next();
         }
      };
   }

   @Override
   public boolean shouldNotSnapTo(Snapper.Element element) {
      return this.selection.contains((HudElement)element);
   }

   @Override
   public int getSnappingRange() {
      return this.hud.snappingRange.get();
   }

   private void onRender(int mouseX, int mouseY) {
      for (HudElement element : this.hud) {
         if (!element.isActive()) {
            this.renderElement(element, this.inactiveBg, this.inactiveOl);
         }
      }

      if (this.pressed && !this.dragging) {
         this.fillSelection(mouseX, mouseY);
      }

      for (HudElement elementx : this.selection) {
         this.renderElement(elementx, this.hoverBg, this.hoverOl);
      }

      if (this.pressed && !this.dragging) {
         this.selection.clear();
      }

      if (this.pressed && !this.dragging) {
         int x1 = Math.min(this.clickX, mouseX);
         int x2 = Math.max(this.clickX, mouseX);
         int y1 = Math.min(this.clickY, mouseY);
         int y2 = Math.max(this.clickY, mouseY);
         this.renderQuad(x1, y1, x2 - x1, y2 - y1, this.selectionBg, this.selectionOl);
      }

      if (!this.pressed) {
         HudElement hovered = this.getHovered(mouseX, mouseY);
         if (hovered != null) {
            this.renderElement(hovered, this.hoverBg, this.hoverOl);
         }
      }
   }

   private HudElement getHovered(int mouseX, int mouseY) {
      for (HudElement element : this.hud) {
         if (mouseX >= element.x && mouseX <= element.x + element.getWidth() && mouseY >= element.y && mouseY <= element.y + element.getHeight()) {
            return element;
         }
      }

      return null;
   }

   private void renderQuad(double x, double y, double w, double h, Color bgColor, Color olColor) {
      Renderer2D.COLOR.quad(x + 1.0, y + 1.0, w - 2.0, h - 2.0, bgColor);
      Renderer2D.COLOR.quad(x, y, w, 1.0, olColor);
      Renderer2D.COLOR.quad(x, y + h - 1.0, w, 1.0, olColor);
      Renderer2D.COLOR.quad(x, y + 1.0, 1.0, h - 2.0, olColor);
      Renderer2D.COLOR.quad(x + w - 1.0, y + 1.0, 1.0, h - 2.0, olColor);
   }

   private void renderElement(HudElement element, Color bgColor, Color olColor) {
      this.renderQuad(element.x, element.y, element.getWidth(), element.getHeight(), bgColor, olColor);
   }

   @Override
   public void extractRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
      int s = SpecterCore.mc.getWindow().getGuiScale();
      mouseX *= s;
      mouseY *= s;
      this.themeColors();
      Utils.unscaledProjection();
      boolean renderSplitLines = this.pressed && !this.selection.isEmpty() && this.moved;
      if (renderSplitLines || this.splitLinesAnimation > 0.0) {
         this.renderSplitLines(renderSplitLines, delta / 20.0F);
      }

      renderElements(context);
      Renderer2D.COLOR.begin();
      this.onRender(mouseX, mouseY);
      Renderer2D.COLOR.render();
      Utils.scaledProjection();
      this.renderCards(context, mouseX / s, mouseY / s);
      this.renderHint(context, mouseX / s, mouseY / s);
      this.runAfterRenderTasks();
   }

   private void renderCards(GuiGraphicsExtractor ctx, int mx, int my) {
      CardSpot hovered = this.heldCard != null ? this.heldCard : (this.pressed ? null : CardLayout.at(mx, my));
      int screenW = SpecterCore.mc.getWindow().getGuiScaledWidth();
      int screenH = SpecterCore.mc.getWindow().getGuiScaledHeight();
      if (com.jfant.specter.render.CardDrag.grid) this.grid(ctx, screenW, screenH);
      if (this.resizing != null) this.resizeTick(mx, my);
      // snap guides of the drag in progress: dashed accent lines across the screen
      float gx = com.jfant.specter.render.CardDrag.guideX;
      float gy = com.jfant.specter.render.CardDrag.guideY;
      if (this.heldCard != null) {
         int guide = Pal.a(Pal.accent, 0xC0);
         if (!Float.isNaN(gx)) {
            int x = Math.round(gx);
            for (int y = 0; y < screenH; y += 5) ctx.fill(x, y, x + 1, Math.min(screenH, y + 3), guide);
         }

         if (!Float.isNaN(gy)) {
            int y = Math.round(gy);
            for (int x = 0; x < screenW; x += 5) ctx.fill(x, y, Math.min(screenW, x + 3), y + 1, guide);
         }
      }

      for (CardSpot card : CardSpot.all()) {
         float[] rect = RECT;
         if (CardLayout.liveRect(card, rect)) {
            int x1 = (int)Math.floor(rect[0]) - 1;
            int y1 = (int)Math.floor(rect[1]) - 1;
            int x2 = (int)Math.ceil(rect[0] + rect[2]) + 1;
            int y2 = (int)Math.ceil(rect[1] + rect[3]) + 1;
            boolean selected = card == this.selectedCard;
            boolean hot = card == hovered || card == this.resizing;
            if (hot && !selected) {
               ctx.fill(x1, y1, x2, y2, Pal.a(Pal.accent, 0x18));
            }

            int edge = selected ? Pal.accent : hot ? Pal.a(Pal.divider, 0xE0) : Pal.a(Pal.divider, 0x60);
            ctx.fill(x1, y1, x2, y1 + 1, edge);
            ctx.fill(x1, y2 - 1, x2, y2, edge);
            ctx.fill(x1, y1 + 1, x1 + 1, y2 - 1, edge);
            ctx.fill(x2 - 1, y1 + 1, x2, y2 - 1, edge);
            if (selected) {
               int knob = Pal.knob;
               for (int c = 0; c < 4; c++) {
                  int hx = (c & 1) != 0 ? x2 : x1;
                  int hy = (c & 2) != 0 ? y2 : y1;
                  PurpleCard.fillRounded(ctx, hx - 2, hy - 2, hx + 2, hy + 2, 1, 15, knob, knob);
                  PurpleCard.strokeRounded(ctx, hx - 2, hy - 2, hx + 2, hy + 2, 1, Pal.accent, Pal.accent);
               }

               this.nameChip(ctx, card, x1, y1, y2, screenW);
            }
         }
      }
   }

   /** "Totem Counter · 65%" above the selected card (below it at the top of the screen). */
   private void nameChip(GuiGraphicsExtractor ctx, CardSpot card, int x1, int y1, int y2, int screenW) {
      long percent = card.owner().settings.get("scale") instanceof com.jfant.specter.core.settings.DoubleSetting scale ? Math.round(scale.get() * 100.0) : -1L;
      com.jfant.specter.gui.theme.Param.HudStyle style = com.jfant.specter.render.HudCards.style(card);
      long key = percent * 16L + style.ordinal();
      if (card != this.chipFor || key != this.chipKey) {
         this.chipFor = card;
         this.chipKey = key;
         this.chipText = card.owner().title + (percent >= 0 ? " · " + percent + "%" : "") + " · " + style.name();
      }

      String text = this.chipText;
      int w = CardText.width(text) + 8;
      int h = 12;
      int x = Math.max(2, Math.min(x1, screenW - w - 2));
      int y = y1 - h - 3 < 2 ? y2 + 3 : y1 - h - 3;
      PurpleCard.fillRounded(ctx, x, y, x + w, y + h, 3, 15, Pal.tooltip, Pal.tooltip);
      PurpleCard.strokeRounded(ctx, x, y, x + w, y + h, 3, Pal.accent, Pal.accent);
      CardText.draw(ctx, text, (float)(x + 4), (float)(y + 2), Pal.textStrong, true);
   }

   private boolean inCard(double x, double y) {
      return x >= this.cardX && x < this.cardX + this.cardW && y >= this.cardY && y < this.cardY + this.cardH;
   }

   /** The toolbar at the bottom: Add, Snap, Style, HUD Settings, Done. Fades while a card is dragged. */
   private void renderHint(GuiGraphicsExtractor ctx, int mx, int my) {
      int screenW = SpecterCore.mc.getWindow().getGuiScaledWidth();
      int screenH = SpecterCore.mc.getWindow().getGuiScaledHeight();
      int bh = 16;
      int gap = 4;
      int total = 0;
      for (int i = 0; i < TOOLBAR.length; i++) total += CardText.width(this.toolLabel(i)) + 14 + (i > 0 ? gap : 0);
      this.cardW = Math.min(screenW - 8, total + 12);
      this.cardH = bh + 10 + 11;
      this.cardX = (screenW - this.cardW) / 2;
      this.cardY = screenH - this.cardH - 6;
      float fade = this.heldCard != null ? 0.4F : 1.0F;
      com.jfant.specter.render.QuadBatch.pushAlpha(fade);
      try {
         com.jfant.specter.render.HudCards.draw(ctx, com.jfant.specter.gui.theme.Param.HudStyle.Rounded, 1.0F, this.cardX, this.cardY, this.cardX + this.cardW, this.cardY + this.cardH, Pal.accent, Pal.accent2);
         String tip = this.selectedCard != null
            ? "Arrows move (Shift: 10)  ·  wheel: size  ·  S: style  ·  R: reset  ·  Delete: off  ·  Alt: no snap"
            : "Drag cards (Alt: no snap)  ·  click to select  ·  right-click for settings";
         CardText.draw(ctx, CardText.fit(tip, this.cardW - 12), (float)(this.cardX + 6), (float)(this.cardY + 5), Pal.textDim, true);
         int x = this.cardX + 6;
         int y = this.cardY + 16;
         for (int i = 0; i < TOOLBAR.length; i++) {
            String label = this.toolLabel(i);
            int w = CardText.width(label) + 14;
            this.tools[i][0] = x;
            this.tools[i][1] = y;
            this.tools[i][2] = w;
            this.tools[i][3] = bh;
            boolean hover = mx >= x && mx < x + w && my >= y && my < y + bh;
            boolean lit = i == 1 && com.jfant.specter.render.CardDrag.snap;
            PurpleCard.fillRounded(ctx, x, y, x + w, y + bh, 3, 15, hover ? Pal.buttonHover : Pal.buttonTop, hover ? Pal.buttonTop : Pal.buttonBottom);
            int edge = hover || lit ? Pal.accent : Pal.edge;
            PurpleCard.strokeRounded(ctx, x, y, x + w, y + bh, 3, edge, edge);
            CardText.draw(ctx, label, x + (w - CardText.width(label)) / 2.0F, y + (bh - 8) / 2.0F, hover ? Pal.textStrong : Pal.text, true);
            x += w + gap;
         }
      } finally {
         com.jfant.specter.render.QuadBatch.popAlpha();
      }
   }

   public static void renderElements(GuiGraphicsExtractor drawContext) {
      Hud hud = Hud.get();
      boolean inactiveOnly = Utils.canUpdate() && hud.active;
      HudRenderer.INSTANCE.begin(drawContext);

      for (HudElement element : hud) {
         element.updatePos();
         if (inactiveOnly) {
            if (!element.isActive()) {
               element.render(HudRenderer.INSTANCE);
            }
         } else {
            element.render(HudRenderer.INSTANCE);
         }
      }

      HudRenderer.INSTANCE.end();
   }

   private void renderSplitLines(boolean increment, double delta) {
      if (increment) {
         this.splitLinesAnimation += delta * 6.0;
      } else {
         this.splitLinesAnimation -= delta * 6.0;
      }

      this.splitLinesAnimation = Mth.clamp(this.splitLinesAnimation, 0.0, 1.0);
      Renderer2D renderer = Renderer2D.COLOR;
      renderer.begin();
      double w = Utils.getWindowWidth();
      double h = Utils.getWindowHeight();
      double w3 = w / 3.0;
      double h3 = h / 3.0;
      int prevA = this.splitLinesColor.a;
      this.splitLinesColor.a = (int)(this.splitLinesColor.a * this.splitLinesAnimation);
      this.renderSplitLine(renderer, w3, 0.0, w3, h);
      this.renderSplitLine(renderer, w3 * 2.0, 0.0, w3 * 2.0, h);
      this.renderSplitLine(renderer, 0.0, h3, w, h3);
      this.renderSplitLine(renderer, 0.0, h3 * 2.0, w, h3 * 2.0);
      this.splitLinesColor.a = prevA;
      renderer.render();
   }

   private void renderSplitLine(Renderer2D renderer, double x, double y, double destX, double destY) {
      double incX = 0.0;
      double incY = 0.0;
      if (x == destX) {
         incY = Utils.getWindowWidth() / 25.0;
      } else {
         incX = Utils.getWindowWidth() / 25.0;
      }

      do {
         renderer.line(x, y, x + incX, y + incY, this.splitLinesColor);
         x += incX * 2.0;
         y += incY * 2.0;
      } while (!(x >= destX) || !(y >= destY));
   }

   public static boolean isOpen() {
      // 26.x renders loading frames before the client entrypoint has set SpecterCore.mc
      if (SpecterCore.mc == null || SpecterCore.mc.gui == null) {
         return false;
      }

      Screen s = SpecterCore.mc.gui.screen();
      return s instanceof HudEditorScreen
         || s instanceof HudElementPanel
         || s instanceof HudAddPanel
         || s instanceof AddHudElementScreen
         || s instanceof HudElementPresetsScreen
         || s instanceof HudElementScreen
         || s instanceof HudTab.HudScreen;
   }

   private class SelectionBox implements Snapper.Element {
      private int x;
      private int y;
      private final int width;
      private final int height;

      public SelectionBox() {
         int x1 = 2147483647;
         int y1 = 2147483647;
         int x2 = 0;
         int y2 = 0;

         for (HudElement element : HudEditorScreen.this.selection) {
            if (element.getX() < x1) {
               x1 = element.getX();
            } else if (element.getX() > x2) {
               x2 = element.getX();
            }

            if (element.getX2() < x1) {
               x1 = element.getX2();
            } else if (element.getX2() > x2) {
               x2 = element.getX2();
            }

            if (element.getY() < y1) {
               y1 = element.getY();
            } else if (element.getY() > y2) {
               y2 = element.getY();
            }

            if (element.getY2() < y1) {
               y1 = element.getY2();
            } else if (element.getY2() > y2) {
               y2 = element.getY2();
            }
         }

         this.x = x1;
         this.y = y1;
         this.width = x2 - x1;
         this.height = y2 - y1;
      }

      @Override
      public int getX() {
         return this.x;
      }

      @Override
      public int getY() {
         return this.y;
      }

      @Override
      public int getWidth() {
         return this.width;
      }

      @Override
      public int getHeight() {
         return this.height;
      }

      @Override
      public void setPos(int x, int y) {
         for (HudElement element : HudEditorScreen.this.selection) {
            element.setPos(x + (element.x - this.x), y + (element.y - this.y));
         }

         this.x = x;
         this.y = y;
      }

      @Override
      public void move(int deltaX, int deltaY) {
         int lastX = this.x;
         int lastY = this.y;
         int border = Hud.get().border.get();
         this.x = Mth.clamp(this.x + deltaX, border, Utils.getWindowWidth() - this.width - border);
         this.y = Mth.clamp(this.y + deltaY, border, Utils.getWindowHeight() - this.height - border);

         for (HudElement element : HudEditorScreen.this.selection) {
            element.move(this.x - lastX, this.y - lastY);
         }
      }
   }
}
