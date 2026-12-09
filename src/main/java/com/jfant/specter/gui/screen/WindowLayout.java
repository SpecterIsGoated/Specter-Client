package com.jfant.specter.gui.screen;

import com.mojang.blaze3d.platform.InputConstants;
import com.jfant.specter.anim.Animator;
import com.jfant.specter.anim.Channel;
import com.jfant.specter.anim.Motion;
import com.jfant.specter.anim.Spec;
import com.jfant.specter.anim.Tween;
import com.jfant.specter.core.settings.Setting;
import com.jfant.specter.core.settings.SettingGroup;
import com.jfant.specter.core.systems.modules.Category;
import com.jfant.specter.core.systems.modules.Module;
import com.jfant.specter.core.systems.modules.Modules;
import com.jfant.specter.gui.theme.Pal;
import com.jfant.specter.render.Glyph;
import com.jfant.specter.render.PurpleCard;
import com.jfant.specter.render.QuadBatch;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;

/**
 * The Window layout (optional; Panels is the default): one centered window with a nav rail (Pinned, Recent, the categories, Specter+) and the
 * selected category's modules as cards or rows. Clicks follow the owner's rules: the switch toggles, anywhere else
 * (left or right) opens the settings sheet, middle-click or Shift+click pins.
 */
final class WindowLayout {
   static final Object PINNED = new Object();
   static final Object RECENT = new Object();
   static final Object PLUS = new Object();
   private static final int RAIL_W = 96;
   private static final int RAIL_SMALL = 24;
   private static final int RAIL_ROW = 16;
   private static final int CARD_MIN_W = 128;
   private static final int CARD_H = 36;
   private static final int LIST_ROW = 14;
   private static final int GAP = 6;
   private static final int HEAD = 24;
   private static final int FOOTER = 14;

   enum Sort {
      AZ("A-Z"),
      ON("On first"),
      RECENT("Recently used");

      final String title;

      Sort(String title) {
         this.title = title;
      }
   }

   private final SpecterScreen screen;
   private Object selected;
   private boolean listView;
   private Sort sort;
   private final Scroll scroll = new Scroll();
   private final Tween swap = Tween.progress(Spec.POP_IN, false);
   private int swapDir = 1;
   private final List<Object> rail = new ArrayList<>();
   // results cache
   private final List<Module> shown = new ArrayList<>();
   private final Map<Module, String> settingHit = new IdentityHashMap<>();
   private final Map<Category, Integer> matchCount = new IdentityHashMap<>();
   private Object cachedSel;
   private String cachedQuery;
   private int cachedStamp = Integer.MIN_VALUE;
   private int keyed = -1;
   /** When the cards started coming in (screen open), for the stagger. */
   private double enteredAt = Motion.now();
   private static final double STAGGER = 0.018;
   private static final double STAGGER_CAP = 0.16;
   private static final double ENTER = 0.22;
   // last layout
   int x;
   int y;
   int w;
   int h;
   private int railW;
   private int cx;
   private int cy;
   private int cw;
   private int ch;
   private int cols;
   private int itemW;
   private int itemH;
   private final int[] contentRect = new int[4];
   private static final Object[] VIEW_LABELS = {"", ""};
   private static final Ui.Joiner RAIL_HINT = new Ui.Joiner();
   private static final Ui.Joiner CARD_HINT = new Ui.Joiner();
   private String countText = "";
   private int countOn = -1;
   private int countAll = -1;

   WindowLayout(SpecterScreen screen) {
      this.screen = screen;
      this.listView = "list".equals(GuiState.get("view", "grid"));
      this.sort = parseSort(GuiState.get("sort", "AZ"));
      String cat = GuiState.get("category", "");
      for (Category c : Modules.loopCategories()) {
         if (this.selected == null || c.name.equals(cat)) this.selected = c;
         if (c.name.equals(cat)) break;
      }

      if ("pinned".equals(cat)) this.selected = PINNED;
      if ("recent".equals(cat)) this.selected = RECENT;
      this.swap.set(1.0);
   }

   private static Sort parseSort(String s) {
      try {
         return Sort.valueOf(s);
      } catch (IllegalArgumentException e) {
         return Sort.AZ;
      }
   }

   static boolean plusInstalled() {
      return SpecterScreen.plusInstalled();
   }

   boolean plusSelected() {
      return this.selected == PLUS;
   }

   /** Content rect (for the Specter+ markers). */
   int[] content() {
      this.contentRect[0] = this.cx;
      this.contentRect[1] = this.cy;
      this.contentRect[2] = this.cw;
      this.contentRect[3] = this.ch;
      return this.contentRect;
   }

   // ---- layout ------------------------------------------------------------------------------------------------

   void layout(int vw, int vh) {
      int areaTop = 28;
      int areaBottom = vh - 4;
      this.w = Math.min(vw - 8, Math.max(440, Math.min(640, vw - 16)));
      this.h = Math.min(areaBottom - areaTop, Math.max(240, Math.min(400, vh - 36)));
      this.x = (vw - this.w) / 2;
      this.y = areaTop + (areaBottom - areaTop - this.h) / 2;
      this.railW = this.w < 440 || vh < 270 ? RAIL_SMALL : RAIL_W;
      this.cx = this.x + this.railW + 8;
      this.cy = this.y + HEAD + 4;
      this.cw = this.x + this.w - 8 - this.cx;
      this.ch = this.y + this.h - FOOTER - 2 - this.cy;
      if (this.listView) {
         this.cols = Math.max(1, Math.min(3, (this.cw + GAP) / (150 + GAP)));
         this.itemH = LIST_ROW;
      } else {
         this.cols = Math.max(1, (this.cw + GAP) / (CARD_MIN_W + GAP));
         this.itemH = CARD_H;
      }

      this.itemW = (this.cw - (this.cols - 1) * GAP) / this.cols;
      this.rail.clear();
      this.rail.add(PINNED);
      this.rail.add(RECENT);
      this.rail.add(null);
      for (Category c : Modules.loopCategories()) this.rail.add(c);
      this.rail.add(null);
      this.rail.add(PLUS);
   }

   private int railY(int index) {
      int y = this.y + 8;
      for (int i = 0; i < index; i++) y += this.rail.get(i) == null ? 9 : RAIL_ROW;
      return y;
   }

   // ---- the modules shown -------------------------------------------------------------------------------------

   private int stamp() {
      int s = 0;
      for (Module m : Modules.get().getAll()) {
         if (m.favorite) s = s * 31 + m.name.hashCode();
      }

      s = s * 31 + Recent.list().size() + (Recent.list().isEmpty() ? 0 : Recent.list().getFirst().name.hashCode());
      if (this.sort == Sort.ON) {
         for (Module m : Modules.get().getAll()) if (m.isActive()) s = s * 17 + 1;
      }

      return s * 7 + this.sort.ordinal();
   }

   private List<Module> modules(String query) {
      int stamp = this.stamp();
      if (this.selected == this.cachedSel && query.equals(this.cachedQuery) && stamp == this.cachedStamp) {
         return this.shown;
      }

      this.cachedSel = this.selected;
      this.cachedQuery = query;
      this.cachedStamp = stamp;
      this.shown.clear();
      this.settingHit.clear();
      this.matchCount.clear();
      this.keyed = Math.min(this.keyed, 0);
      if (!query.isEmpty()) {
         this.search(query);
         return this.shown;
      }

      if (this.selected instanceof Category c) {
         for (Module m : Modules.get().getGroup(c)) if (!m.hiddenInGui) this.shown.add(m);
      } else if (this.selected == PINNED) {
         for (Module m : Modules.get().getAll()) if (m.favorite && !m.hiddenInGui) this.shown.add(m);
      } else if (this.selected == RECENT) {
         this.shown.addAll(Recent.list());
         return this.shown;
      }

      switch (this.sort) {
         case AZ -> this.shown.sort(Comparator.comparing(m -> m.title));
         case ON -> this.shown.sort(Comparator.comparing((Module m) -> !m.isActive()).thenComparing(m -> m.title));
         case RECENT -> this.shown.sort(Comparator.comparing((Module m) -> {
            int i = Recent.list().indexOf(m);
            return i < 0 ? Integer.MAX_VALUE : i;
         }).thenComparing(m -> m.title));
      }

      return this.shown;
   }

   /** Ranked search: exact title, prefix, word start, contains, alias, setting title, description. */
   private void search(String q) {
      List<Module> all = new ArrayList<>();
      Map<Module, Integer> rank = new IdentityHashMap<>();
      for (Module m : Modules.get().getAll()) {
         if (m.hiddenInGui) continue;
         String t = m.title.toLowerCase(Locale.ROOT);
         int r = -1;
         if (t.equals(q)) r = 0;
         else if (t.startsWith(q)) r = 1;
         else if (t.contains(" " + q)) r = 2;
         else if (t.contains(q) || m.name.contains(q)) r = 3;
         else if (aliasHit(m, q)) r = 4;
         else {
            String hit = settingHit(m, q);
            if (hit != null) {
               r = 5;
               this.settingHit.put(m, hit);
            } else if (m.description != null && m.description.toLowerCase(Locale.ROOT).contains(q)) {
               r = 6;
            } else if (fuzzy(t, q)) {
               r = 7;
            }
         }

         if (r >= 0) {
            all.add(m);
            rank.put(m, r);
            this.matchCount.merge(m.category, 1, Integer::sum);
         }
      }

      all.sort(Comparator.comparing((Module m) -> rank.get(m)).thenComparing(m -> m.title));
      this.shown.addAll(all);
   }

   /** Typo tolerance for titles only: the whole title or one of its words within about a third of the query's length. */
   private static boolean fuzzy(String title, String q) {
      if (q.length() < 3) return false;
      int allowed = Math.max(1, q.length() / 3);
      if (com.jfant.specter.core.utils.Utils.levenshteinDistance(q, title, 1, 1, 1) <= allowed) return true;
      for (String word : title.split(" ")) {
         if (word.length() + allowed < q.length()) continue;
         String part = word.length() > q.length() + 1 ? word.substring(0, q.length()) : word;
         if (com.jfant.specter.core.utils.Utils.levenshteinDistance(q, part, 1, 1, 1) <= allowed) return true;
      }

      return false;
   }

   /** Restarts the card stagger (the screen opened again). */
   void entered() {
      this.enteredAt = Motion.now();
   }

   /** 0..1 arrival of the i-th card: 18 ms apart, the last one starting at most 160 ms in. */
   private float arrival(int i) {
      if (Motion.reduced() || !Motion.plays(Channel.GUI)) return 1.0F;
      double t = (Motion.now() - this.enteredAt - Math.min(i * STAGGER, STAGGER_CAP)) / ENTER;
      if (t >= 1.0) return 1.0F;
      if (t <= 0.0) return 0.0F;
      float k = (float)t;
      return 1.0F - (1.0F - k) * (1.0F - k) * (1.0F - k);
   }

   private static boolean aliasHit(Module m, String q) {
      if (m.aliases == null) return false;
      for (String a : m.aliases) if (a.toLowerCase(Locale.ROOT).contains(q)) return true;
      return false;
   }

   private static String settingHit(Module m, String q) {
      for (SettingGroup g : m.settings) {
         for (Setting<?> s : g) {
            if (s.title.toLowerCase(Locale.ROOT).contains(q)) return s.title;
         }
      }

      return null;
   }

   // ---- render ------------------------------------------------------------------------------------------------

   void render(GuiGraphicsExtractor ctx, int mx, int my, String query, float alpha) {
      List<Module> list = this.modules(query);
      PurpleCard.shadow(ctx, this.x, this.y, this.x + this.w, this.y + this.h, PurpleCard.radius(), Pal.shadowSize + 4, Pal.a(0xFF000000, Math.round(0x40 + 0x50 * Pal.shadow)), 3.0F);
      PurpleCard.card(ctx, this.x, this.y, this.x + this.w, this.y + this.h);
      this.renderRail(ctx, mx, my, query);
      Ui.fill(ctx, this.x + this.railW, this.y + 6, this.x + this.railW + 1, this.y + this.h - 6, Pal.divider);
      this.header(ctx, mx, my, query, list);
      float k = this.swap.getF();
      float travel = (float)Motion.amount(Channel.GUI);
      ctx.pose().pushMatrix();
      ctx.pose().translate((1.0F - k) * 12.0F * this.swapDir * travel, 0.0F);
      QuadBatch.pushAlpha(k);
      ctx.enableScissor(this.cx - 3, this.cy - 2, this.cx + this.cw + 3, this.cy + this.ch);
      try {
         if (this.selected == PLUS && query.isEmpty()) {
            this.plusPage(ctx, mx, my);
         } else {
            this.items(ctx, mx, my, list, query);
         }
      } finally {
         ctx.disableScissor();
         QuadBatch.popAlpha();
         ctx.pose().popMatrix();
      }

      this.scroll.bar(ctx, this.x + this.w - 3, this.cy, this.ch);
      int fy = this.y + this.h - FOOTER - 1;
      Ui.fill(ctx, this.cx, fy, this.x + this.w - 8, fy + 1, Pal.fade(Pal.divider, 0.6F));
   }

   /** The footer line (drawn after everything so it shows this frame's hint). */
   void footer(GuiGraphicsExtractor ctx, String line) {
      int fy = this.y + this.h - FOOTER - 1;
      String text = line.isEmpty() ? "Click a module for its settings. The switch turns it on and off. Middle-click pins." : line;
      Ui.text(ctx, Ui.fit(text, this.x + this.w - 8 - this.cx), this.cx, Ui.textY(fy + 1, FOOTER), line.isEmpty() ? Pal.textMuted : Pal.textDim);
   }

   private String railLabel(Object o) {
      if (o == PINNED) return "Pinned";
      if (o == RECENT) return "Recent";
      if (o == PLUS) return "Specter+";
      return ((Category)o).name;
   }

   private void renderRail(GuiGraphicsExtractor ctx, int mx, int my, String query) {
      boolean small = this.railW == RAIL_SMALL;
      int left = this.x + 4;
      int width = this.railW - 8;
      int selIndex = this.rail.indexOf(this.selected);
      float pillY = Animator.follow(this, "rail-pill", this.railY(Math.max(0, selIndex)), 0.12, Channel.GUI);
      for (int i = 0; i < this.rail.size(); i++) {
         Object o = this.rail.get(i);
         int ry = this.railY(i);
         if (o == null) {
            Ui.fill(ctx, left + 4, ry + 4, left + width - 4, ry + 5, Pal.fade(Pal.divider, 0.7F));
            continue;
         }

         boolean over = Ui.in(mx, my, left, ry, width, RAIL_ROW);
         boolean sel = o == this.selected && query.isEmpty();
         float lit = Ui.hover(o, "rail", over);
         float picked = Animator.progress(o, "rail-sel", sel, Spec.TINT);
         int fill = Ui.mix(Ui.alpha(Pal.cardHover, lit), Pal.cardActive, picked);
         if ((fill >>> 24) > 2) PurpleCard.fillRounded(ctx, left, ry, left + width, ry + RAIL_ROW, PurpleCard.radiusSmall(), 15, fill, fill);
         boolean dim = !query.isEmpty() && o instanceof Category c && !this.matchCount.containsKey(c);
         int color = Ui.mix(Ui.mix(Pal.textDim, Pal.text, lit), Pal.textStrong, picked);
         if (dim) color = Ui.alpha(color, 0.4F);
         int ix = left + 4;
         if (o instanceof Category c) {
            ItemStack icon = c.iconSafe();
            if (icon != null && !icon.isEmpty()) {
               ctx.pose().pushMatrix();
               ctx.pose().translate(ix, ry + 4);
               ctx.pose().scale(0.5F, 0.5F);
               Ui.item(ctx, icon, 0, 0);
               ctx.pose().popMatrix();
            }
         } else {
            Glyph g = o == PINNED ? Glyph.STAR : o == RECENT ? Glyph.RESET : Glyph.PLUS;
            Ui.glyph(ctx, g, ix, ry + 4, 8, o == PLUS ? Pal.plusAccent : color);
         }

         if (!small) {
            Ui.text(ctx, Ui.fit(this.railLabel(o), width - 34), ix + 13, Ui.textY(ry, RAIL_ROW), o == PLUS ? Ui.mix(Pal.plusAccent, Pal.textStrong, picked) : color);
            String badge = this.badge(o, query);
            if (!badge.isEmpty()) {
               boolean any = !query.isEmpty() || !badge.equals("0");
               Ui.textRight(ctx, badge, left + width - 4, Ui.textY(ry, RAIL_ROW), any ? Ui.alpha(Pal.accent, 0.9F) : Pal.textMuted);
            }
         }

         if (over) {
            Ui.hint = RAIL_HINT.join(o, this.railLabel(o), o == PINNED ? ": modules you pinned (middle-click a module)." : o == RECENT ? ": modules whose settings you opened lately." : o == PLUS ? ": the premium add-on." : ".", "", "");
            if (small) Ui.tip = this.railLabel(o);
         }
      }

      if (selIndex >= 0 && query.isEmpty()) {
         int py = Math.round(pillY) + 4;
         PurpleCard.fillRounded(ctx, left - 2, py, left, py + 8, 1, 15, Pal.accent, Pal.accent2);
      }
   }

   private String badge(Object o, String query) {
      if (!query.isEmpty()) {
         Integer n = o instanceof Category c ? this.matchCount.get(c) : null;
         return n == null ? "" : Ui.number(n);
      }

      if (o instanceof Category c) {
         int on = 0;
         for (Module m : Modules.get().getGroup(c)) if (m.isActive() && !m.hiddenInGui) on++;
         return on == 0 ? "" : Ui.number(on);
      } else if (o == PINNED) {
         int n = 0;
         for (Module m : Modules.get().getAll()) if (m.favorite && !m.hiddenInGui) n++;
         return n == 0 ? "" : Ui.number(n);
      }

      return "";
   }

   private void header(GuiGraphicsExtractor ctx, int mx, int my, String query, List<Module> list) {
      int hy = this.y + 6;
      String title = !query.isEmpty() ? "Results" : this.railLabel(this.selected);
      Ui.text(ctx, title, this.cx, Ui.textY(hy, 14), Pal.title);
      Ui.text(ctx, title, this.cx + 1, Ui.textY(hy, 14), Pal.title);
      int on = 0;
      for (Module m : list) if (m.isActive()) on++;
      if (on != this.countOn || list.size() != this.countAll) {
         this.countOn = on;
         this.countAll = list.size();
         this.countText = !query.isEmpty() ? list.size() + (list.size() == 1 ? " match" : " matches") : on + " of " + list.size() + " on";
      }

      if (this.selected != PLUS || !query.isEmpty()) {
         Ui.text(ctx, this.countText, this.cx + Ui.width(title) + 8, Ui.textY(hy, 14), Pal.textDim);
      }

      int right = this.x + this.w - 8;
      if (this.selected != PLUS && query.isEmpty()) {
         int sw = Ui.chipWidth(this.sort.title);
         int sx = right - sw;
         boolean overSort = Ui.in(mx, my, sx, hy, sw, 14);
         Ui.chip(ctx, this.sort, this.sort.title, sx, hy, sw, 14, false, overSort);
         if (overSort) Ui.hint = "Sort: " + this.sort.title + ". Click to change.";
         int gx = sx - 4 - 32;
         int segX = gx;
         Ui.segmented(ctx, this, VIEW_LABELS, this.listView ? 1 : 0, segX, hy, 32, 14, mx, my);
         Ui.glyph(ctx, Glyph.GRID, segX + 4, hy + 3, 8, this.listView ? Pal.textDim : Pal.accentText);
         Ui.glyph(ctx, Glyph.LIST, segX + 20, hy + 3, 8, this.listView ? Pal.accentText : Pal.textDim);
         if (Ui.in(mx, my, segX, hy, 32, 14)) Ui.hint = "Cards or a compact list.";
      }

      Ui.fill(ctx, this.cx, this.y + HEAD + 1, right, this.y + HEAD + 2, Pal.divider);
   }

   private void items(GuiGraphicsExtractor ctx, int mx, int my, List<Module> list, String query) {
      int rows = (list.size() + this.cols - 1) / this.cols;
      this.scroll.size(this.ch, rows * (this.itemH + (this.listView ? 2 : GAP)));
      int off = this.scroll.offset();
      boolean live = Ui.in(mx, my, this.cx, this.cy, this.cw, this.ch);
      if (list.isEmpty()) {
         String empty = !query.isEmpty() ? "Nothing matches \"" + query + "\"." : this.selected == PINNED ? "Nothing pinned yet. Middle-click a module to pin it." : this.selected == RECENT ? "Modules whose settings you open show here." : "No modules here.";
         Ui.textCentered(ctx, empty, this.cx + this.cw / 2, this.cy + 20, Pal.textDim);
         return;
      }

      int step = this.itemH + (this.listView ? 2 : GAP);
      for (int i = 0; i < list.size(); i++) {
         int col = i % this.cols;
         int row = i / this.cols;
         int ix = this.cx + col * (this.itemW + GAP);
         int iy = this.cy + row * step - off;
         if (iy + this.itemH < this.cy || iy > this.cy + this.ch) continue;
         Module m = list.get(i);
         int hx = live ? mx : -9999;
         int hy = live ? my : -9999;
         float in = this.arrival(i);
         if (in <= 0.01F) continue;
         boolean staged = in < 0.999F;
         if (staged) {
            ctx.pose().pushMatrix();
            ctx.pose().translate(0.0F, (1.0F - in) * 6.0F);
            QuadBatch.pushAlpha(in);
         }

         try {
            if (this.listView) {
               this.row(ctx, m, ix, iy, this.itemW, hx, hy);
            } else {
               this.card(ctx, m, ix, iy, this.itemW, this.itemH, hx, hy, this.settingHit.get(m));
            }
         } finally {
            if (staged) {
               QuadBatch.popAlpha();
               ctx.pose().popMatrix();
            }
         }

         if (i == this.keyed && !query.isEmpty()) Ui.focusRing(ctx, ix, iy, this.itemW, this.itemH, 1.0F);
      }
   }

   private void card(GuiGraphicsExtractor ctx, Module m, int x, int y, int w, int h, int mx, int my, String hit) {
      boolean over = Ui.in(mx, my, x, y, w, h);
      boolean on = m.isActive();
      float lit = Ui.hover(m, "card", over);
      float onT = Animator.progress(m, "lit", on, Spec.TINT_LIT);
      float down = Ui.pressed(m);
      int fill = Ui.mix(Ui.mix(Pal.card, Pal.cardHover, lit), Pal.cardActive, Math.min(1.0F, down * 1.4F));
      int r = PurpleCard.radiusSmall() + 1;
      PurpleCard.fillRounded(ctx, x, y, x + w, y + h, r, 15, fill, fill);
      int edge = Ui.mix(Pal.fade(Pal.edge, 0.55F), Ui.alpha(Pal.accent, 0.5F), lit);
      PurpleCard.strokeRounded(ctx, x, y, x + w, y + h, r, edge, edge);
      this.flash(ctx, m, on, x, y, w, h, r);
      if (onT > 0.01F) {
         PurpleCard.fillRounded(ctx, x + 1, y + 4, x + 3, y + h - 4, 1, 15, Ui.alpha(Pal.accent, onT), Ui.alpha(Pal.accent2, onT));
      }

      boolean open = this.screen.sheetOpenFor(m);
      int nameColor = Ui.mix(Ui.mix(Pal.textDim, Pal.textStrong, onT), Pal.accent, open ? 1.0F : 0.0F);
      Ui.text(ctx, Ui.fit(m.title, w - 42), x + 8, y + 6, nameColor);
      String sub = hit != null ? "Setting: " + hit : m.description == null ? "" : m.description;
      int subRoom = w - 16;
      boolean bound = m.keybind.isSet();
      String bind = bound ? BindLabels.of(m) : "";
      int bindW = bound ? Math.min(48, Ui.width(bind) + 8) : 0;
      if (bound) subRoom -= bindW + 4;
      if (m.favorite) subRoom -= 12;
      Ui.text(ctx, Ui.fit(sub, subRoom), x + 8, y + 20, hit != null ? Ui.alpha(Pal.accent, 0.85F) : Pal.textMuted);
      Ui.toggle(ctx, m, x + w - 28, y + 5, on);
      int bx = x + w - 6;
      if (m.favorite || over) {
         Ui.glyph(ctx, m.favorite ? Glyph.STAR_FILLED : Glyph.STAR, bx - 8, y + h - 12, 8, m.favorite ? Pal.accent : Ui.alpha(Pal.textDim, lit * 0.6F));
         bx -= 12;
      }

      if (bound) {
         int left = bx - bindW;
         PurpleCard.fillRounded(ctx, left, y + h - 13, bx, y + h - 3, 2, 15, Pal.inset, Pal.inset);
         Ui.textCentered(ctx, Ui.fit(bind, bindW - 4), left + bindW / 2, y + h - 12, Pal.textDim);
      }

      if (over) {
         Ui.hint = CARD_HINT.join(m, m.title, m.description == null || m.description.isEmpty() ? "" : " - ", m.description == null ? "" : m.description, "");
      }
   }

   /** The toggle-flash sweep (success colour on, danger colour off), as the Panels rows do. */
   private void flash(GuiGraphicsExtractor ctx, Module m, boolean on, int x, int y, int w, int h, int radius) {
      if (Ui.config() != null && !Ui.config().toggleFlash.get()) return;
      float flash = Animator.pulse(m, "toggled");
      if (flash <= 0.01F) return;
      float reach = Math.min(1.0F, (1.0F - flash) * 1.5F + 0.12F);
      int tint = on ? Pal.toggleOn : Pal.toggleOff;
      int strong = Math.round(flash * 88.0F) << 24 | tint & 0xFFFFFF;
      int weak = Math.round(flash * 38.0F) << 24 | tint & 0xFFFFFF;
      PurpleCard.fillRounded(ctx, x + 1, y, x + 1 + Math.round((w - 2) * reach), y + h, radius, 15, strong, weak);
   }

   private void row(GuiGraphicsExtractor ctx, Module m, int x, int y, int w, int mx, int my) {
      boolean over = Ui.in(mx, my, x, y, w, LIST_ROW);
      boolean on = m.isActive();
      float lit = Ui.hover(m, "card", over);
      float onT = Animator.progress(m, "lit", on, Spec.TINT_LIT);
      Ui.wash(ctx, x, y, w, LIST_ROW, lit);
      this.flash(ctx, m, on, x, y, w, LIST_ROW, 3);
      if (onT > 0.01F) Ui.fill(ctx, x, y + 3, x + 2, y + LIST_ROW - 3, Ui.alpha(Pal.accent, onT));
      int color = Ui.mix(Ui.mix(Pal.textDim, Pal.textStrong, onT), Pal.accent, this.screen.sheetOpenFor(m) ? 1.0F : 0.0F);
      String name = Ui.fit(m.title, w - 34 - (m.favorite ? 10 : 0));
      Ui.text(ctx, name, x + 6, Ui.textY(y, LIST_ROW), color);
      if (m.favorite) Ui.glyph(ctx, Glyph.STAR_FILLED, x + 9 + Ui.width(name), y + 4, 7, Pal.accent);
      Ui.toggle(ctx, m, x + w - 26, y + 2, on);
      if (over) {
         Ui.hint = CARD_HINT.join(m, m.title, m.description == null || m.description.isEmpty() ? "" : " - ", m.description == null ? "" : m.description, "");
      }
   }

   private void plusPage(GuiGraphicsExtractor ctx, int mx, int my) {
      if (plusInstalled()) {
         // Specter+ draws its own panel at the content's top left (marker "Specter+ Panel" / "Specter+ Content")
         return;
      }

      int mid = this.cx + this.cw / 2;
      int top = this.cy + this.ch / 2 - 40;
      Ui.glyph(ctx, Glyph.PLUS, mid - 8, top, 16, Pal.plusAccent);
      Ui.textCentered(ctx, "Specter+", mid, top + 22, Pal.textStrong);
      Ui.textCentered(ctx, Ui.fit("Premium modules on top of Specter. Ask in the Specter Discord.", this.cw - 20), mid, top + 36, Pal.textDim);
      int bw = 110;
      boolean over = Ui.in(mx, my, mid - bw / 2, top + 52, bw, 16);
      Ui.button(ctx, this, "Open the Discord", mid - bw / 2, top + 52, bw, 16, over);
   }

   // ---- input -------------------------------------------------------------------------------------------------

   boolean contains(int mx, int my) {
      return Ui.in(mx, my, this.x, this.y, this.w, this.h);
   }

   private void select(Object o) {
      if (o == this.selected) return;
      int from = this.rail.indexOf(this.selected);
      int to = this.rail.indexOf(o);
      this.swapDir = to >= from ? 1 : -1;
      this.selected = o;
      this.scroll.reset();
      this.swap.set(0.0).to(1.0, Spec.POP_IN);
      GuiState.put("category", o == PINNED ? "pinned" : o == RECENT ? "recent" : o == PLUS ? "plus" : ((Category)o).name);
   }

   void click(int mx, int my, int button, String query) {
      if (mx < this.x + this.railW) {
         for (int i = 0; i < this.rail.size(); i++) {
            Object o = this.rail.get(i);
            if (o != null && Ui.in(mx, my, this.x + 4, this.railY(i), this.railW - 8, RAIL_ROW)) {
               Ui.press(o);
               if (!query.isEmpty()) this.screen.clearSearch();
               this.select(o);
               return;
            }
         }

         return;
      }

      int hy = this.y + 6;
      int right = this.x + this.w - 8;
      if (my >= hy && my < hy + 14 && this.selected != PLUS && query.isEmpty()) {
         int sw = Ui.chipWidth(this.sort.title);
         if (Ui.in(mx, my, right - sw, hy, sw, 14)) {
            this.sort = Sort.values()[(this.sort.ordinal() + 1) % Sort.values().length];
            GuiState.put("sort", this.sort.name());
            return;
         }

         int segX = right - sw - 4 - 32;
         if (Ui.in(mx, my, segX, hy, 32, 14)) {
            this.listView = Ui.segmentAt(2, segX, 32, mx) == 1;
            GuiState.put("view", this.listView ? "list" : "grid");
            this.scroll.reset();
            return;
         }
      }

      if (this.selected == PLUS && query.isEmpty()) {
         int mid = this.cx + this.cw / 2;
         int top = this.cy + this.ch / 2 - 40;
         if (!plusInstalled() && Ui.in(mx, my, mid - 55, top + 52, 110, 16)) {
            Ui.press(this);
            this.screen.openDiscordPage();
         }

         return;
      }

      if (!Ui.in(mx, my, this.cx, this.cy, this.cw, this.ch)) return;
      Module m = this.at(mx, my);
      if (m != null) this.clickModule(m, mx, my, button);
   }

   private Module at(int mx, int my) {
      List<Module> list = this.shown;
      int step = this.itemH + (this.listView ? 2 : GAP);
      int col = (mx - this.cx) / (this.itemW + GAP);
      int row = (my - this.cy + this.scroll.offset()) / step;
      if (col < 0 || col >= this.cols || row < 0) return null;
      int i = row * this.cols + col;
      if (i >= list.size()) return null;
      int ix = this.cx + col * (this.itemW + GAP);
      int iy = this.cy + row * step - this.scroll.offset();
      return Ui.in(mx, my, ix, iy, this.itemW, this.itemH) ? list.get(i) : null;
   }

   private void clickModule(Module m, int mx, int my, int button) {
      int col = (mx - this.cx) / (this.itemW + GAP);
      int ix = this.cx + col * (this.itemW + GAP);
      int step = this.itemH + (this.listView ? 2 : GAP);
      int row = (my - this.cy + this.scroll.offset()) / step;
      int iy = this.cy + row * step - this.scroll.offset();
      boolean pin = button == InputConstants.MOUSE_BUTTON_MIDDLE || button == InputConstants.MOUSE_BUTTON_LEFT && Ui.shiftDown();
      if (pin) {
         m.favorite = !m.favorite;
         SpecterScreen.notify(m.favorite ? "Pinned " + m.title + "." : "Unpinned " + m.title + ".");
         return;
      }

      boolean onSwitch = this.listView
         ? Ui.in(mx, my, ix + this.itemW - 30, iy, 30, LIST_ROW)
         : Ui.in(mx, my, ix + this.itemW - 32, iy + 1, 32, 15);
      if (button == InputConstants.MOUSE_BUTTON_LEFT && onSwitch) {
         m.toggle();
      } else if (button == InputConstants.MOUSE_BUTTON_LEFT || button == InputConstants.MOUSE_BUTTON_RIGHT) {
         Ui.press(m);
         this.screen.openModule(m);
      }
   }

   void scrolled(int mx, int my, double amount) {
      if (Ui.in(mx, my, this.cx, this.cy, this.cw, this.ch)) this.scroll.by(amount);
   }

   // ---- search keys -------------------------------------------------------------------------------------------

   void moveKeyed(int delta) {
      if (this.shown.isEmpty()) return;
      this.keyed = Math.max(0, Math.min(this.shown.size() - 1, this.keyed + delta));
      int step = this.itemH + (this.listView ? 2 : GAP);
      int top = this.keyed / this.cols * step;
      if (top < this.scroll.target()) this.scroll.to(top);
      else if (top + this.itemH > this.scroll.target() + this.ch) this.scroll.to(top + this.itemH - this.ch);
   }

   /** Enter in the search field: open the selected (or first) result; Shift+Enter toggles it. */
   void enter(boolean shift) {
      if (this.shown.isEmpty()) return;
      Module m = this.shown.get(Math.max(0, Math.min(this.keyed, this.shown.size() - 1)));
      if (shift) {
         m.toggle();
      } else {
         this.screen.openModule(m);
      }
   }

   void queryChanged() {
      this.keyed = 0;
      this.scroll.reset();
   }
}
