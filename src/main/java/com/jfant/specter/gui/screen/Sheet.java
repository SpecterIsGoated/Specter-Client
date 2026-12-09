package com.jfant.specter.gui.screen;

import com.mojang.blaze3d.platform.InputConstants;
import com.jfant.specter.anim.Animator;
import com.jfant.specter.anim.Channel;
import com.jfant.specter.anim.Motion;
import com.jfant.specter.anim.Spec;
import com.jfant.specter.anim.Tween;
import com.jfant.specter.core.SpecterCore;
import com.jfant.specter.core.events.meteor.ModuleBindChangedEvent;
import com.jfant.specter.core.settings.SettingGroup;
import com.jfant.specter.core.systems.modules.Module;
import com.jfant.specter.core.utils.misc.Keybind;
import com.jfant.specter.core.utils.misc.NbtUtils;
import com.jfant.specter.gui.theme.Pal;
import com.jfant.specter.render.Glyph;
import com.jfant.specter.render.PurpleCard;
import com.jfant.specter.render.QuadBatch;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.nbt.CompoundTag;

/**
 * The centered settings panel: a modal card over a dimmed GUI with the page's header (title, switch, bind, pin, menu,
 * close), tabs or section chips, a filter, the settings themselves and a footer that explains whatever is under the
 * mouse. Opens and closes with a short fade and slide (position and fade only, never scale).
 */
final class Sheet {
   static final int MIN_W = 300;
   static final int MAX_W = 460;
   private static final int PAD = 8;
   private static final int FOOTER = 14;
   private static final Ui.Joiner CHIP_HINT = new Ui.Joiner();
   private final List<Page> tabs;
   private int tab;
   final SettingsPanel panel = new SettingsPanel();
   private final TextField filter = new TextField("Filter settings");
   private final Tween presence = Tween.progress(Spec.POP_IN, false);
   private boolean closing;
   private final KeyCard bind;
   private int width;
   private float shownHeight = -1;
   private List<String> about = List.of();
   private int aboutWidth = -1;
   // last layout
   int x;
   int y;
   int w;
   int h;
   private int headerH;
   private int bodyTop;
   private int bodyH;
   private int switchX;
   private int iconsX;
   private int chipsY;
   private int filterX;
   private int filterW;
   private String hovered = "";

   Sheet(List<Page> tabs, int width) {
      this.tabs = tabs;
      this.width = width;
      this.presence.set(0.0).to(1.0, Spec.POP_IN);
      this.filter.onChange = () -> this.panel.filter(this.filter.text);
      this.select(0);
      Module module = this.module();
      this.bind = module == null ? null : new KeyCard(
         "Bind",
         "Press a key or a mouse button (not left or right) to toggle this module. Escape cancels, Delete clears.",
         () -> module.keybind,
         () -> SpecterCore.EVENT_BUS.post(ModuleBindChangedEvent.get(module)),
         () -> {
            module.keybind.set(Keybind.none());
            SpecterCore.EVENT_BUS.post(ModuleBindChangedEvent.get(module));
         }
      );
   }

   static Sheet of(Page page) {
      return new Sheet(List.of(page), MAX_W);
   }

   Page page() {
      return this.tabs.get(this.tab);
   }

   Object key() {
      return this.tabs.getFirst().key;
   }

   Module module() {
      return this.page().key instanceof Module m ? m : null;
   }

   private void select(int i) {
      this.tab = i;
      this.panel.setPage(this.tabs.get(i));
      this.filter.setText("");
      this.panel.filter("");
   }

   /** Opens with the filter set (search results that matched a setting, not the module). */
   void filterBy(String text) {
      this.filter.setText(text);
      this.panel.filter(text);
   }

   boolean closing() {
      return this.closing;
   }

   void close() {
      if (!this.closing) {
         this.closing = true;
         this.presence.to(0.0, Spec.POP_OUT);
         for (Page p : this.tabs) {
            if (p.onClose != null) p.onClose.run();
         }
         Focus.clear();
         if (Popup.current() != null) Popup.close();
      }
   }

   void reopen() {
      this.closing = false;
      this.presence.to(1.0, Spec.POP_IN);
   }

   boolean gone() {
      return this.closing && this.presence.done();
   }

   float shown() {
      return this.presence.getF();
   }

   // ---- layout ------------------------------------------------------------------------------------------------

   private boolean showChips() {
      return this.tabs.size() > 1 || this.panel.sections().size() > 1 || this.wantsFilter();
   }

   private boolean wantsFilter() {
      Page p = this.page();
      int n = 0;
      for (SettingGroup g : p.settings) {
         for (com.jfant.specter.core.settings.Setting<?> s : g) n++;
      }
      return n > 8;
   }

   private void layout(int vw, int vh) {
      this.w = Math.max(Math.min(MIN_W, vw - 16), Math.min(this.width, vw - 40));
      if (this.aboutWidth != this.w) {
         this.aboutWidth = this.w;
         String d = this.page().description;
         this.about = d.isEmpty() ? List.of() : Ui.wrap(d, this.w - 2 * PAD - 4);
         if (this.about.size() > 2) {
            this.about = List.of(this.about.get(0), Ui.fit(this.about.get(1) + " ...", this.w - 2 * PAD - 4));
         }
      }

      this.headerH = 24 + this.about.size() * 10 + (this.about.isEmpty() ? 0 : 3) + (this.showChips() ? 18 : 0) + 4;
      int content = this.panel.editing() ? 190 : this.panel.contentHeight(this.w - 4);
      int wanted = Math.max(140, Math.min(vh - 40, this.headerH + content + FOOTER + 6));
      if (this.shownHeight < 0) this.shownHeight = wanted;
      this.shownHeight = Animator.follow(this, "height", wanted, 0.1, Channel.GUI);
      this.h = Math.round(this.shownHeight);
      this.x = (vw - this.w) / 2;
      this.y = Math.max(28, (vh - this.h) / 2);
      if (this.y + this.h > vh - 6) this.y = Math.max(6, vh - 6 - this.h);
      this.bodyTop = this.y + this.headerH;
      this.bodyH = this.h - this.headerH - FOOTER - 2;
   }

   // ---- render ------------------------------------------------------------------------------------------------

   /** Draws the scrim and the sheet. {@code k} is the screen's own presence (for closing the whole GUI). */
   void render(GuiGraphicsExtractor ctx, int vw, int vh, int mx, int my, float screen) {
      if (this.page().refresh != null) this.page().refresh.run();
      this.layout(vw, vh);
      float k = this.presence.getF() * screen;
      ctx.fill(0, 0, vw, vh, Ui.alpha(Pal.overlay, k));
      float travel = (float)Motion.amount(Channel.GUI);
      ctx.pose().pushMatrix();
      ctx.pose().translate(0.0F, (1.0F - this.presence.getF()) * 10.0F * travel);
      QuadBatch.pushAlpha(k);
      boolean live = !this.closing && Popup.current() == null;
      int hx = live ? mx : -9999;
      int hy = live ? my : -9999;
      String hintBefore = Ui.hint;
      Ui.hint = "";

      try {
         PurpleCard.shadow(ctx, this.x, this.y, this.x + this.w, this.y + this.h, PurpleCard.radius(), 10.0F, Pal.a(0xFF000000, Math.round(0x50 + 0x50 * Pal.shadow)), 3.0F);
         PurpleCard.card(ctx, this.x, this.y, this.x + this.w, this.y + this.h);
         this.header(ctx, hx, hy);
         this.panel.render(ctx, this.x + 2, this.bodyTop, this.w - 4, this.bodyH, hx, hy);
         this.footer(ctx);
      } finally {
         QuadBatch.popAlpha();
         ctx.pose().popMatrix();
         if (Ui.hint.isEmpty()) Ui.hint = hintBefore;
      }
   }

   private void header(GuiGraphicsExtractor ctx, int mx, int my) {
      Page page = this.page();
      int left = this.x + PAD;
      int right = this.x + this.w - PAD;
      int rowY = this.y + 6;
      // icons, right to left: close, menu, pin
      int icon = 14;
      int ix = right - icon;
      if (Ui.iconButton(ctx, this, Glyph.CLOSE, ix, rowY, icon, mx, my, Pal.textDim)) Ui.hint = "Close (Esc).";
      ix -= icon + 2;
      if (Ui.iconButton(ctx, this, Glyph.MORE, ix, rowY, icon, mx, my, Pal.textDim)) Ui.hint = "More: copy, paste, reset.";
      Module module = this.module();
      if (module != null) {
         ix -= icon + 2;
         boolean pinned = module.favorite;
         if (Ui.iconButton(ctx, this, pinned ? Glyph.STAR_FILLED : Glyph.STAR, ix, rowY, icon, mx, my, pinned ? Pal.accent : Pal.textDim)) {
            Ui.hint = pinned ? "Pinned to favourites. Click to unpin." : "Pin to favourites.";
         }
      }

      this.iconsX = ix;
      int titleRight = ix - 6;
      if (page.on != null) {
         this.switchX = ix - 6 - 30;
         Ui.bigSwitch(ctx, page.key, this.switchX, rowY, page.on.getAsBoolean());
         if (Ui.in(mx, my, this.switchX, rowY, 30, 14)) Ui.hint = page.on.getAsBoolean() ? "On. Click to switch off." : "Off. Click to switch on.";
         titleRight = this.switchX - 6;
      }

      if (this.bind != null) {
         int bw = 84;
         this.bind.x = titleRight - bw;
         this.bind.y = rowY - 2;
         this.bind.w = bw;
         this.bind.h = 18;
         this.bind.render(ctx, mx, my);
         titleRight = this.bind.x - 6;
      }

      int tx = left;
      if (page.back != null) {
         if (Ui.iconButton(ctx, page, Glyph.CHEVRON_LEFT, tx - 2, rowY, icon, mx, my, Pal.textDim)) Ui.hint = "Back.";
         tx += icon + 2;
      }

      if (module != null) {
         String cat = module.category.name;
         int cw = Ui.chipWidth(cat);
         Ui.chip(ctx, module.category, cat, tx, rowY + 1, cw, 12, false, false);
         tx += cw + 6;
      }

      Ui.text(ctx, Ui.fit(page.title, Math.max(20, titleRight - tx)), tx, Ui.textY(rowY, 14), Pal.title);
      int ty = this.y + 24;
      for (String line : this.about) {
         Ui.text(ctx, line, left, ty, Pal.textDim);
         ty += 10;
      }

      if (!this.about.isEmpty()) ty += 3;
      this.chipsY = ty;
      if (this.showChips()) {
         this.chips(ctx, left, ty, right - left, mx, my);
      }

      Ui.fill(ctx, this.x + 4, this.bodyTop - 2, this.x + this.w - 4, this.bodyTop - 1, Pal.divider);
   }

   private void chips(GuiGraphicsExtractor ctx, int left, int top, int width, int mx, int my) {
      boolean filterOn = this.wantsFilter() && !this.panel.editing();
      this.filterW = filterOn ? Math.min(120, width / 3) : 0;
      this.filterX = left + width - this.filterW;
      int room = width - (filterOn ? this.filterW + 6 : 0);
      int cx = left;
      if (this.tabs.size() > 1) {
         for (int i = 0; i < this.tabs.size(); i++) {
            Page p = this.tabs.get(i);
            int cw = Ui.chipWidth(p.title);
            if (cx + cw > left + room) break;
            Ui.chip(ctx, p, p.title, cx, top, cw, 14, i == this.tab, Ui.in(mx, my, cx, top, cw, 14));
            cx += cw + 4;
         }
      } else if (this.panel.filter().isEmpty() && !this.panel.editing()) {
         SettingGroup current = this.panel.currentSection();
         for (SettingGroup g : this.panel.sections()) {
            int cw = Ui.chipWidth(g.name);
            if (cx + cw > left + room) break;
            boolean over = Ui.in(mx, my, cx, top, cw, 14);
            Ui.chip(ctx, g, g.name, cx, top, cw, 14, g == current, over);
            if (over) Ui.hint = CHIP_HINT.join(g, "Jump to ", g.name, ".", "");
            cx += cw + 4;
         }
      }

      if (filterOn) {
         this.filter.render(ctx, this.filterX, top, this.filterW, 14);
         if (this.filter.text.isEmpty() && !this.filter.focused()) {
            Ui.glyph(ctx, Glyph.SEARCH, this.filterX + this.filterW - 12, top + 3, 8, Pal.textDim);
         }
      }
   }

   private void footer(GuiGraphicsExtractor ctx) {
      int fy = this.y + this.h - FOOTER - 1;
      String line = Ui.hint;
      if (line.isEmpty()) {
         line = this.panel.editing() ? "Esc goes back." : "Right-click a setting to reset it. Esc closes.";
      }

      this.hovered = line;
      Ui.fill(ctx, this.x + 4, fy, this.x + this.w - 4, fy + 1, Pal.fade(Pal.divider, 0.6F));
      Ui.text(ctx, Ui.fit(line, this.w - 2 * PAD), this.x + PAD, Ui.textY(fy + 1, FOOTER), Pal.textMuted);
   }

   // ---- input -------------------------------------------------------------------------------------------------

   /** @return false when the click was outside (the caller closes the sheet). */
   boolean click(int mx, int my, int button) {
      if (!Ui.in(mx, my, this.x, this.y, this.w, this.h)) {
         return false;
      }

      int rowY = this.y + 6;
      int right = this.x + this.w - PAD;
      int icon = 14;
      Module module = this.module();
      Page page = this.page();
      if (Ui.in(mx, my, right - icon, rowY, icon, icon)) {
         this.close();
         return true;
      }

      if (Ui.in(mx, my, right - 2 * icon - 2, rowY, icon, icon)) {
         this.menu(right - 2 * icon - 2, rowY, icon);
         return true;
      }

      if (module != null && Ui.in(mx, my, right - 3 * icon - 4, rowY, icon, icon)) {
         module.favorite = !module.favorite;
         return true;
      }

      if (page.back != null && Ui.in(mx, my, this.x + PAD - 2, rowY, icon, icon)) {
         page.back.run();
         return true;
      }

      if (page.toggle != null && Ui.in(mx, my, this.switchX, rowY, 30, 14)) {
         if (button != InputConstants.MOUSE_BUTTON_RIGHT) page.toggle.run();
         return true;
      }

      if (this.bind != null && this.bind.contains(mx, my)) {
         if (button == InputConstants.MOUSE_BUTTON_RIGHT) {
            this.bind.reset();
         } else {
            this.bind.click(mx, my, button, false);
         }
         return true;
      }

      if (this.showChips() && my >= this.chipsY && my < this.chipsY + 14) {
         if (this.filterW > 0 && this.filter.click(mx, my)) return true;
         int cx = this.x + PAD;
         int room = this.w - 2 * PAD - (this.filterW > 0 ? this.filterW + 6 : 0);
         if (this.tabs.size() > 1) {
            for (int i = 0; i < this.tabs.size(); i++) {
               int cw = Ui.chipWidth(this.tabs.get(i).title);
               if (cx + cw > this.x + PAD + room) break;
               if (Ui.in(mx, my, cx, this.chipsY, cw, 14)) {
                  if (i != this.tab) this.select(i);
                  return true;
               }
               cx += cw + 4;
            }
         } else {
            for (SettingGroup g : this.panel.sections()) {
               int cw = Ui.chipWidth(g.name);
               if (cx + cw > this.x + PAD + room) break;
               if (Ui.in(mx, my, cx, this.chipsY, cw, 14)) {
                  this.panel.scrollTo(g);
                  return true;
               }
               cx += cw + 4;
            }
         }
         return true;
      }

      this.panel.click(mx, my, button);
      return true;
   }

   private void menu(int ax, int ay, int size) {
      Module module = this.module();
      Popup.Menu menu = new Popup.Menu(this);
      if (module != null) {
         menu.add("Copy settings", Glyph.LIST, () -> {
            CompoundTag tag = new CompoundTag();
            tag.putString("name", module.name);
            tag.put("settings", module.settings.toTag());
            NbtUtils.toClipboard(tag);
            SpecterScreen.notify("Copied " + module.title + "'s settings.");
         });
         menu.add("Paste settings", Glyph.PLUS, () -> {
            CompoundTag tag = NbtUtils.fromClipboard();
            if (tag == null || !tag.getStringOr("name", "").equals(module.name)) {
               SpecterScreen.notify("The clipboard has no settings for " + module.title + ".");
            } else {
               tag.getCompound("settings").ifPresent(module.settings::fromTag);
               SpecterScreen.notify("Pasted " + module.title + "'s settings.");
            }
         });
         menu.check("Chat message on toggle", () -> module.chatFeedback, () -> module.chatFeedback = !module.chatFeedback);
         menu.check("Pinned to favourites", () -> module.favorite, () -> module.favorite = !module.favorite);
      }

      if (this.page().menu != null) this.page().menu.accept(menu);
      int changed = this.panel.modifiedCount();
      if (this.page().settings.groups.isEmpty() || this.page().extrasFirst) {
         menu.show(ax + size - menu.widthNeeded(), ay, menu.widthNeeded(), size);
         return;
      }

      menu.danger(changed > 0 ? "Reset all settings (" + changed + " changed)" : "Reset all settings", Glyph.RESET, () -> {
         this.panel.resetAll();
         SpecterScreen.notify("Reset " + this.page().title + " to its defaults.");
      });
      menu.show(ax + size - menu.widthNeeded(), ay, menu.widthNeeded(), size);
   }

   void scrolled(int mx, int my, double amount) {
      if (Ui.in(mx, my, this.x, this.bodyTop, this.w, this.bodyH)) {
         this.panel.scrolled(amount);
      }
   }

   /** Esc: leave a sub-page first, then close. */
   void escape() {
      if (this.panel.editing()) {
         this.panel.closeEditor();
      } else if (!this.filter.text.isEmpty()) {
         this.filter.setText("");
         this.panel.filter("");
      } else {
         this.close();
      }
   }

   /** Ctrl+F focuses the filter. */
   void focusFilter() {
      if (this.wantsFilter()) this.filter.focus();
   }
}
