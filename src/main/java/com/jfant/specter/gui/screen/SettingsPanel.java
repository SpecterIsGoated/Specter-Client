package com.jfant.specter.gui.screen;

import com.mojang.blaze3d.platform.InputConstants;
import com.jfant.specter.anim.Animator;
import com.jfant.specter.anim.Spec;
import com.jfant.specter.core.settings.Setting;
import com.jfant.specter.core.settings.SettingGroup;
import com.jfant.specter.core.systems.modules.Module;
import com.jfant.specter.gui.theme.Pal;
import com.jfant.specter.render.Glyph;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * The settings of one page (a module, the client, a profile...) as grouped, foldable sections of cards. Used as the body
 * of the Sheet and of the HUD element side panel. Layout is cached and only redone when something that shapes it
 * changes (width, filter, a setting's visibility, a section folding).
 */
final class SettingsPanel {
   private static final int GAP = 4;
   private static final int TITLE_ROW = 24;
   static final int SECTION_ROW = 16;
   private Page page;
   private final Map<Setting<?>, Card> cards = new IdentityHashMap<>();
   private Editor editor;
   final Scroll scroll = new Scroll();
   private final List<SettingsPanel.Placed> placed = new ArrayList<>();
   private final List<SettingGroup> sections = new ArrayList<>();
   private final List<Integer> sectionTops = new ArrayList<>();
   private List<String> descriptionLines = List.of();
   private int contentHeight;
   private int stamp;
   private boolean laidOut;
   private String filter = "";
   /** Draw a title row with the page name and switch (the HUD side panel). The Sheet draws its own header. */
   boolean titled;
   /** Show the page description above the cards. */
   boolean described;
   private int x;
   private int y;
   private int w;
   private int h;
   private int regionTop;
   private int regionHeight;
   private int left;
   private int cw;
   private Setting<?> pulse;

   Module module() {
      return this.page != null && this.page.key instanceof Module module ? module : null;
   }

   Page page() {
      return this.page;
   }

   Object pageKey() {
      return this.page == null ? null : this.page.key;
   }

   void setModule(Module module) {
      if (module == null) {
         this.setPage(null);
      } else if (this.module() != module) {
         this.setPage(Page.of(module));
      }
   }

   void setPage(Page page) {
      if (this.page == null || page == null || this.page.key != page.key) {
         this.page = page;
         this.cards.clear();
         this.editor = null;
         this.scroll.reset();
         this.laidOut = false;
         this.filter = "";
         if (page != null) {
            page.settings.onActivated();
         }
      }
   }

   void open(Editor editor) {
      this.editor = editor;
   }

   void closeEditor() {
      this.editor = null;
      Focus.clear();
   }

   boolean editing() {
      return this.editor != null;
   }

   Editor editor() {
      return this.editor;
   }

   void filter(String text) {
      String f = text == null ? "" : text.trim().toLowerCase(Locale.ROOT);
      if (!f.equals(this.filter)) {
         this.filter = f;
         this.scroll.reset();
      }
   }

   String filter() {
      return this.filter;
   }

   private Card cardFor(Setting<?> setting) {
      return this.cards.computeIfAbsent(setting, s -> {
         Card card = Cards.create((Setting<?>)s, this);
         if (this.page.modified != null) card.modified = () -> this.page.modified.test(s);
         return card;
      });
   }

   private boolean passes(Setting<?> setting) {
      return this.filter.isEmpty()
         || setting.title.toLowerCase(Locale.ROOT).contains(this.filter)
         || setting.description != null && setting.description.toLowerCase(Locale.ROOT).contains(this.filter);
   }

   /** A number that changes whenever the layout would. No allocation. */
   private int stampFor(int cw) {
      int s = System.identityHashCode(this.page);
      s = 31 * s + cw;
      s = 31 * s + this.filter.hashCode();
      s = 31 * s + (this.described ? 1 : 0);
      for (SettingGroup group : this.page.settings) {
         s = 31 * s + (group.sectionExpanded ? 7 : 3);
         int bits = 0;
         int i = 0;
         for (Setting<?> setting : group) {
            if (setting.isVisible()) bits ^= 1 << (i & 31) | i * 0x9E3779B9;
            i++;
         }
         s = 31 * s + bits;
      }
      s = 31 * s + this.page.extras.size();
      for (Card card : this.page.extras) s = 31 * s + card.layoutStamp();
      return s;
   }

   private void layout(int cw) {
      int now = this.stampFor(cw);
      if (this.laidOut && now == this.stamp) {
         return;
      }

      this.stamp = now;
      this.laidOut = true;
      this.placed.clear();
      this.sections.clear();
      this.sectionTops.clear();
      this.descriptionLines = this.described && !this.page.description.isEmpty() ? Ui.wrap(this.page.description, cw) : List.of();
      int cursor = 2 + (this.descriptionLines.isEmpty() ? 0 : this.descriptionLines.size() * 10 + 6);
      int half = (cw - GAP) / 2;
      List<List<Card>> groups = new ArrayList<>();
      List<SettingGroup> owners = new ArrayList<>();

      for (SettingGroup group : this.page.settings) {
         List<Card> visible = new ArrayList<>();

         for (Setting<?> setting : group) {
            if (setting.isVisible() && this.passes(setting)) {
               visible.add(this.cardFor(setting));
            }
         }

         if (!visible.isEmpty()) {
            groups.add(visible);
            owners.add(group);
         }
      }

      if (this.page.extrasFirst && !this.page.extras.isEmpty() && this.filter.isEmpty()) {
         cursor = this.flow(this.page.extras, cursor, cw, half);
         if (!groups.isEmpty()) {
            this.placed.add(new SettingsPanel.Placed(null, null, 0, cursor, cw));
            cursor += 8;
         }
      }

      boolean headed = groups.size() > 1;
      for (int g = 0; g < groups.size(); g++) {
         SettingGroup group = owners.get(g);
         if (headed) {
            this.sections.add(group);
            this.sectionTops.add(cursor);
            this.placed.add(new SettingsPanel.Placed(null, group, 0, cursor, cw));
            cursor += SECTION_ROW + 2;
         }

         if (!headed || group.sectionExpanded || !this.filter.isEmpty()) {
            cursor = this.flow(groups.get(g), cursor, cw, half);
         }

         cursor += 2;
      }

      if (!this.page.extrasFirst && !this.page.extras.isEmpty() && this.filter.isEmpty()) {
         if (!groups.isEmpty()) {
            this.placed.add(new SettingsPanel.Placed(null, null, 0, cursor, cw));
            cursor += 8;
         }

         cursor = this.flow(this.page.extras, cursor, cw, half);
      }

      this.contentHeight = cursor + 4;
   }

   private int flow(List<Card> list, int cursor, int cw, int half) {
      Card waiting = null;

      for (Card card : list) {
         boolean small = card.compact() && card.minWidth() <= half;
         if (small && waiting == null) {
            waiting = card;
         } else if (small) {
            this.placed.add(new SettingsPanel.Placed(waiting, null, 0, cursor, half));
            this.placed.add(new SettingsPanel.Placed(card, null, half + GAP, cursor, cw - half - GAP));
            cursor += Math.max(waiting.height(), card.height()) + GAP;
            waiting = null;
         } else {
            if (waiting != null) {
               this.placed.add(new SettingsPanel.Placed(waiting, null, 0, cursor, cw));
               cursor += waiting.height() + GAP;
               waiting = null;
            }

            this.placed.add(new SettingsPanel.Placed(card, null, 0, cursor, cw));
            cursor += card.heightFor(cw) + GAP;
         }
      }

      if (waiting != null) {
         this.placed.add(new SettingsPanel.Placed(waiting, null, 0, cursor, cw));
         cursor += waiting.height() + GAP;
      }

      return cursor;
   }

   /** Content height for a width (the Sheet sizes itself to it). */
   int contentHeight(int w) {
      if (this.page == null) return 0;
      this.layout(w - 16);
      return this.contentHeight;
   }

   List<SettingGroup> sections() {
      return this.sections;
   }

   /** The section whose header is nearest above the top of the view (scroll-spy for the chips). */
   SettingGroup currentSection() {
      if (this.sections.isEmpty()) return null;
      int top = this.scroll.target() + 4;
      SettingGroup best = this.sections.getFirst();
      for (int i = 0; i < this.sections.size(); i++) {
         if (this.sectionTops.get(i) <= top) best = this.sections.get(i);
      }
      if (this.scroll.target() >= this.scroll.max() && this.scroll.max() > 0) best = this.sections.getLast();
      return best;
   }

   void scrollTo(SettingGroup group) {
      int i = this.sections.indexOf(group);
      if (i >= 0) {
         if (!group.sectionExpanded) {
            group.sectionExpanded = true;
            this.laidOut = false;
         }
         this.scroll.to(this.sectionTops.get(i) - 2);
      }
   }

   /** Scrolls a setting into view and pulses its card (search results). */
   void reveal(Setting<?> setting) {
      for (SettingGroup group : this.page.settings) {
         for (Setting<?> s : group) {
            if (s == setting && !group.sectionExpanded) {
               group.sectionExpanded = true;
               this.laidOut = false;
            }
         }
      }
      this.pulse = setting;
      this.revealPending = true;
   }

   private boolean revealPending;

   void render(GuiGraphicsExtractor ctx, int x, int y, int w, int h, int mx, int my) {
      this.x = x;
      this.y = y;
      this.w = w;
      this.h = h;
      if (this.editor != null) {
         this.editor.render(ctx, x, y, w, h, mx, my);
         return;
      }

      if (this.page == null) {
         Ui.text(ctx, "Pick a module", x + 8, y + 8, Pal.textDim);
         return;
      }

      int top = y;
      if (this.titled) {
         Ui.text(ctx, Ui.fit(this.page.title, this.page.on != null ? w - 52 : w - 12), x + 6, Ui.textY(y, TITLE_ROW), Pal.title);
         if (this.page.on != null) {
            Ui.bigSwitch(ctx, this.page.key, x + w - 36, y + 5, this.page.on.getAsBoolean());
         }

         Ui.fill(ctx, x + 4, y + TITLE_ROW - 1, x + w - 4, y + TITLE_ROW, Pal.divider);
         top = y + TITLE_ROW + 2;
      }

      this.regionTop = top;
      this.regionHeight = y + h - top;
      this.left = x + 6;
      this.cw = w - 16;
      this.layout(this.cw);
      this.scroll.size(this.regionHeight, this.contentHeight);
      if (this.revealPending) {
         this.revealPending = false;
         for (SettingsPanel.Placed p : this.placed) {
            if (p.card() != null && p.card().setting == this.pulse) {
               this.scroll.to(Math.max(0, p.cy() - this.regionHeight / 3));
               Animator.fire(p.card(), "pulse", Spec.MODULE);
            }
         }
      }

      int origin = this.regionTop - this.scroll.offset();
      boolean over = Ui.in(mx, my, x, this.regionTop, w, this.regionHeight);
      int hx = over ? mx : -9999;
      int hy = over ? my : -9999;
      ctx.enableScissor(x, this.regionTop, x + w, this.regionTop + this.regionHeight);
      int textTop = origin + 2;

      for (String line : this.descriptionLines) {
         Ui.text(ctx, line, this.left, textTop, Pal.textDim);
         textTop += 10;
      }

      this.drawPlaced(ctx, this.left, origin, this.cw, hx, hy, this.regionTop, this.regionTop + this.regionHeight);
      if (this.placed.isEmpty() && !this.filter.isEmpty()) {
         Ui.textCentered(ctx, "No setting matches \"" + this.filter + "\"", x + w / 2, this.regionTop + 14, Pal.textDim);
      }

      ctx.disableScissor();
      this.scroll.bar(ctx, x + w - 1, this.regionTop, this.regionHeight);
   }

   private void drawPlaced(GuiGraphicsExtractor ctx, int left, int origin, int cw, int hx, int hy, int clipTop, int clipBottom) {
      for (SettingsPanel.Placed p : this.placed) {
         int top = origin + p.cy();
         if (p.card() == null) {
            if (top + SECTION_ROW < clipTop || top > clipBottom) continue;
            if (p.group() == null) {
               Ui.fill(ctx, left, top + 3, left + cw, top + 4, Pal.divider);
            } else {
               this.sectionHeader(ctx, p.group(), left, top, cw, hx, hy);
            }
         } else {
            Card card = p.card();
            card.x = left + p.cx();
            card.y = top;
            card.w = p.cw();
            card.h = card.heightFor(card.w);
            if (top + card.h >= clipTop && top <= clipBottom) {
               card.render(ctx, hx, hy);
            }
         }
      }
   }

   private void sectionHeader(GuiGraphicsExtractor ctx, SettingGroup group, int left, int top, int cw, int hx, int hy) {
      boolean hover = Ui.in(hx, hy, left, top, cw, SECTION_ROW);
      float lit = Ui.hover(group, "head", hover);
      Ui.wash(ctx, left, top, cw, SECTION_ROW, lit * 0.8F);
      if (hover) {
         Ui.hint = SECTION_HINT.join(group, group.sectionExpanded ? "Click to fold " : "Click to show ", group.name, group.sectionExpanded ? " away." : ".", "");
      }

      boolean open = group.sectionExpanded || !this.filter.isEmpty();
      float o = Animator.progress(group, "open", open, Spec.EXPAND, Spec.COLLAPSE);
      int color = Ui.mix(Pal.title, Pal.accent, lit);
      Ui.glyph(ctx, Glyph.CHEVRON_DOWN, left + 2, top + 4, 8, Ui.alpha(color, o));
      Ui.glyph(ctx, Glyph.CHEVRON_RIGHT, left + 2, top + 4, 8, Ui.alpha(color, 1.0F - o));
      String name = Ui.upper(group.name);
      Ui.text(ctx, name, left + 14, Ui.textY(top, SECTION_ROW), color);
      int lineStart = left + 18 + Ui.width(name);
      int changed = this.modifiedIn(group);
      int lineEnd = left + cw;
      if (changed > 0) {
         String count = SECTION_COUNT.join(group, Ui.number(changed), " changed", "", "");
         int cx = left + cw - Ui.width(count);
         Ui.text(ctx, count, cx, Ui.textY(top, SECTION_ROW), Ui.alpha(Pal.accent, 0.8F));
         lineEnd = cx - 6;
      }

      if (lineEnd > lineStart) {
         Ui.fill(ctx, lineStart, top + SECTION_ROW / 2, lineEnd, top + SECTION_ROW / 2 + 1, Pal.divider);
      }
   }

   private int modifiedIn(SettingGroup group) {
      int n = 0;
      for (Setting<?> setting : group) {
         if (setting.isVisible() && (this.page.modified != null ? this.page.modified.test(setting) : setting.wasChanged())) n++;
      }
      return n;
   }

   boolean click(int mx, int my, int button) {
      if (this.editor != null) {
         return this.editor.click(mx, my, button);
      } else if (this.page == null) {
         return false;
      } else if (this.titled && this.page.toggle != null && Ui.in(mx, my, this.x + this.w - 36, this.y + 5, 30, 14)) {
         if (button != InputConstants.MOUSE_BUTTON_RIGHT) {
            this.page.toggle.run();
         }

         return true;
      } else {
         return Ui.in(mx, my, this.x, this.regionTop, this.w, this.regionHeight) && this.clickPlaced(mx, my, button, this.left, this.regionTop - this.scroll.offset());
      }
   }

   private boolean clickPlaced(int mx, int my, int button, int left, int origin) {
      for (SettingsPanel.Placed p : this.placed) {
         Card card = p.card();
         if (card == null && p.group() != null && Ui.in(mx, my, left, origin + p.cy(), p.cw(), SECTION_ROW)) {
            if (button == InputConstants.MOUSE_BUTTON_RIGHT) {
               // right-click a section header: reset every setting in it
               for (Setting<?> setting : p.group()) {
                  if (setting.wasChanged()) setting.reset();
               }
            } else {
               p.group().sectionExpanded = !p.group().sectionExpanded;
            }

            return true;
         }

         if (card != null && card.contains(mx, my)) {
            if (button == InputConstants.MOUSE_BUTTON_RIGHT) {
               card.reset();
               Animator.fire(card, "reset", Spec.EXPAND);
            } else {
               card.click(mx, my, button, Ui.shiftDown());
            }

            return true;
         }
      }

      return true;
   }

   void scrolled(double amount) {
      if (this.editor != null) {
         this.editor.scrolled(amount);
      } else {
         this.scroll.by(amount);
      }
   }

   /** Resets every visible setting of the page. */
   void resetAll() {
      if (this.page == null) return;
      for (SettingGroup group : this.page.settings) {
         for (Setting<?> setting : group) {
            setting.reset();
         }
      }
   }

   int modifiedCount() {
      if (this.page == null) return 0;
      int n = 0;
      for (SettingGroup group : this.page.settings) n += this.modifiedIn(group);
      return n;
   }

   private static final Ui.Joiner SECTION_HINT = new Ui.Joiner();
   private static final Ui.Joiner SECTION_COUNT = new Ui.Joiner();

   private record Placed(Card card, SettingGroup group, int cx, int cy, int cw) {
   }
}
