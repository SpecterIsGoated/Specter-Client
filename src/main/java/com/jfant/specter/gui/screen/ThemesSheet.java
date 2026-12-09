package com.jfant.specter.gui.screen;

import com.mojang.blaze3d.platform.InputConstants;
import com.jfant.specter.anim.Animator;
import com.jfant.specter.anim.Spec;
import com.jfant.specter.core.SpecterCore;
import com.jfant.specter.core.settings.DoubleSetting;
import com.jfant.specter.core.settings.EnumSetting;
import com.jfant.specter.core.settings.SettingGroup;
import com.jfant.specter.core.settings.Settings;
import com.jfant.specter.gui.theme.Pal;
import com.jfant.specter.gui.theme.Palette;
import com.jfant.specter.gui.theme.Param;
import com.jfant.specter.gui.theme.ThemeDef;
import com.jfant.specter.gui.theme.Themes;
import com.jfant.specter.render.Glyph;
import com.jfant.specter.render.PurpleCard;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** The Themes sheet: a grid of live mini previews (click applies, hover previews), world look and HUD style. */
final class ThemesSheet {
   static final Object KEY = new Object();
   static final int WIDTH = 680;

   /** World look choices: follow the theme, or one look whatever the theme. */
   enum WorldLook {
      Theme("Theme's own"),
      None("None"),
      Christmas("Christmas"),
      Tropical("Tropical Night"),
      Coastal("Coastal Morning"),
      Cinematic("Cinematic");

      final String title;

      WorldLook(String title) {
         this.title = title;
      }

      Param.Ambience ambience() {
         return this == Theme ? null : Param.Ambience.valueOf(this.name());
      }

      static WorldLook of(Param.Ambience a) {
         return a == null ? Theme : WorldLook.valueOf(a.name());
      }

      @Override
      public String toString() {
         return this.title;
      }
   }

   private ThemesSheet() {
   }

   static Sheet create() {
      Settings settings = new Settings();
      SettingGroup look = settings.createGroup("Active theme", true);
      look.add(new EnumSetting.Builder<WorldLook>()
         .name("world-look")
         .description("Snow, haze or a film grade in the world. \"Theme's own\" uses whatever the active theme brings (most bring none).")
         .defaultValue(WorldLook.of(Themes.worldLook()))
         .onChanged(v -> Themes.setWorldLook(v.ambience()))
         .build());
      look.add(new EnumSetting.Builder<Param.HudStyle>()
         .name("hud-style")
         .description("How HUD cards are drawn with this theme. Auto lets each element pick.")
         .defaultValue(Pal.hudStyle)
         .onChanged(v -> Themes.tweak(Param.HUD_STYLE, v.ordinal()))
         .build());
      look.add(new DoubleSetting.Builder()
         .name("hud-card-opacity")
         .description("How solid HUD card backgrounds are.")
         .defaultValue(Pal.hudOpacity)
         .range(0.2, 1.0)
         .sliderRange(0.2, 1.0)
         .decimalPlaces(2)
         .onSliderRelease()
         .onChanged(v -> Themes.tweak(Param.HUD_OPACITY, v))
         .build());
      List<Card> extras = new ArrayList<>();
      Grid grid = new Grid();
      extras.add(grid);
      Page page = new Page(KEY, "Themes", "Restyles the whole client. Click a theme to apply it, hover to preview, right-click for more.", settings, null, null, extras);
      page.extrasFirst = true;
      page.onClose = Themes::endPreview;
      page.menu = menu -> {
         menu.add("Import from clipboard", Glyph.PLUS, ThemesSheet::importClipboard);
         menu.add("Copy share code of " + Themes.active().name, Glyph.LIST, () -> exportTheme(Themes.active(), true));
         menu.add("Copy " + Themes.active().name + " as JSON", Glyph.LIST, () -> exportTheme(Themes.active(), false));
      };
      return new Sheet(List.of(page), WIDTH);
   }

   static void importClipboard() {
      String text = SpecterCore.mc.keyboardHandler.getClipboard();
      try {
         ThemeDef def = Themes.importText(text == null ? "" : text);
         SpecterScreen.notify("Imported " + def.name + ". Click it to apply.");
      } catch (IllegalArgumentException e) {
         SpecterScreen.notify(e.getMessage());
      }
   }

   static void exportTheme(ThemeDef def, boolean compact) {
      SpecterCore.mc.keyboardHandler.setClipboard(compact ? Themes.exportCompact(def) : Themes.export(def));
      SpecterScreen.notify("Copied " + def.name + (compact ? "'s share code." : " as JSON."));
   }

   static void apply(ThemeDef def) {
      if (Themes.active() != def) {
         Themes.apply(def);
         SpecterScreen.notify("Theme: " + def.name);
      }
   }

   /** Customize: built-ins are duplicated first. Opens the editor on the (applied) custom theme. */
   static void customize(ThemeDef def) {
      ThemeDef target = def;
      if (def.builtIn) {
         target = Themes.duplicate(def, def.name + " custom");
         SpecterScreen.notify("Made " + target.name + " to edit (built-in themes stay as they are).");
      }

      Themes.endPreview();
      Themes.apply(target);
      SpecterScreen.open(ThemeEditorSheet.create(target));
   }

   private static void menu(ThemeDef def, int ax, int ay, int aw, int ah) {
      Popup.Menu menu = new Popup.Menu(def);
      if (Themes.active() != def) menu.add("Apply", Glyph.CHECK, () -> apply(def));
      menu.add(def.builtIn ? "Customize (makes a copy)" : "Customize", Glyph.GRID, () -> customize(def));
      menu.add("Duplicate", Glyph.PLUS, () -> {
         ThemeDef copy = Themes.duplicate(def, def.name + " copy");
         SpecterScreen.notify("Made " + copy.name + ".");
      });
      menu.add("Copy share code", Glyph.LIST, () -> exportTheme(def, true));
      menu.add("Copy as JSON", Glyph.LIST, () -> exportTheme(def, false));
      if (!def.builtIn) {
         menu.danger("Reset to " + baseName(def), Glyph.RESET, () -> {
            Themes.resetAll(def);
            SpecterScreen.notify("Reset " + def.name + " to " + baseName(def) + ".");
         });
         menu.danger("Delete", Glyph.CLOSE, () -> {
            Themes.delete(def);
            SpecterScreen.notify("Deleted " + def.name + ".");
         });
      }

      menu.show(ax, ay, aw, ah);
   }

   private static String baseName(ThemeDef def) {
      ThemeDef base = Themes.byId(def.base);
      return base == null ? "its base" : base.name;
   }

   // ---- the grid ----------------------------------------------------------------------------------------------

   /** All themes as tiles plus a "New theme" tile. Its height follows its width. */
   static final class Grid extends Card {
      private static final int MIN_TILE = 150;
      private static final int GAP = 6;
      private static final int TEXT = 24;
      private static final long PREVIEW_DELAY = 300L;
      private static final Ui.Joiner TILE_HINT = new Ui.Joiner();
      private final Map<ThemeDef, Palette> palettes = new IdentityHashMap<>();
      private final Object newTile = new Object();
      private ThemeDef hovered;
      private long hoverSince;
      private boolean previewing;

      Grid() {
         super("Themes", "");
      }

      @Override
      boolean boxed() {
         return false;
      }

      @Override
      int height() {
         return this.heightFor(400);
      }

      private static int columns(int width) {
         return Math.max(2, (width + GAP) / (MIN_TILE + GAP));
      }

      private static int tileH() {
         return ThemePreview.HEIGHT + TEXT + 6;
      }

      @Override
      int heightFor(int width) {
         int n = Themes.all().size() + 1;
         int cols = columns(width);
         int rows = (n + cols - 1) / cols;
         return rows * tileH() + (rows - 1) * GAP;
      }

      @Override
      int layoutStamp() {
         return Themes.all().size();
      }

      private int seenRevision = Integer.MIN_VALUE;

      /** Resolved palettes, kept until a theme changes (edits, tweaks and fades bump the revision). */
      private Palette palette(ThemeDef def) {
         Palette p = this.palettes.get(def);
         if (p == null) {
            p = Themes.resolve(def, new Palette());
            this.palettes.put(def, p);
         }

         return p;
      }

      @Override
      void content(GuiGraphicsExtractor ctx, int mx, int my, boolean hover) {
         List<ThemeDef> all = Themes.all();
         if (Themes.revision() != this.seenRevision) {
            // re-resolve into the same Palette objects (a theme fade bumps the revision every frame)
            this.seenRevision = Themes.revision();
            for (int i = 0; i < all.size(); i++) {
               Palette p = this.palettes.get(all.get(i));
               if (p != null) Themes.resolve(all.get(i), p);
            }
         }

         int cols = columns(this.w);
         int tw = (this.w - (cols - 1) * GAP) / cols;
         int th = tileH();
         ThemeDef over = null;
         for (int i = 0; i <= all.size(); i++) {
            int tx = this.x + i % cols * (tw + GAP);
            int ty = this.y + i / cols * (th + GAP);
            boolean in = Ui.in(mx, my, tx, ty, tw, th);
            if (i == all.size()) {
               this.newTile(ctx, tx, ty, tw, th, in);
               continue;
            }

            ThemeDef def = all.get(i);
            if (in) over = def;
            this.tile(ctx, def, tx, ty, tw, th, in);
         }

         this.hoverPreview(over);
      }

      private void hoverPreview(ThemeDef over) {
         long now = System.currentTimeMillis();
         if (over != this.hovered) {
            this.hovered = over;
            this.hoverSince = now;
            if (over == null && this.previewing) {
               this.previewing = false;
               Themes.endPreview();
            }
         }

         boolean allowed = Ui.config() == null || Ui.config().previewThemesOnHover.get();
         if (over != null && allowed && Popup.current() == null && now - this.hoverSince >= PREVIEW_DELAY) {
            if (over == Themes.active()) {
               if (this.previewing) {
                  this.previewing = false;
                  Themes.endPreview();
               }
            } else {
               this.previewing = true;
               Themes.preview(over);
            }
         }
      }

      private void tile(GuiGraphicsExtractor ctx, ThemeDef def, int tx, int ty, int tw, int th, boolean in) {
         boolean active = Themes.active() == def;
         float lit = Ui.hover(def, "tile", in);
         float sel = Animator.progress(def, "active", active, Spec.TINT);
         int lift = Math.round(lit);
         int top = ty - lift;
         if (lit > 0.01F) {
            PurpleCard.shadow(ctx, tx, top, tx + tw, top + th, PurpleCard.radius(), 5.0F, Ui.alpha(0x60000000, lit), 2.0F);
         }

         int fill = Ui.mix(Pal.card, Pal.cardHover, lit);
         PurpleCard.fillRounded(ctx, tx, top, tx + tw, top + th, PurpleCard.radius(), 15, fill, fill);
         Palette p = this.palette(def);
         int accent = p.get(com.jfant.specter.gui.theme.Token.ACCENT);
         int edge = Ui.mix(Pal.fade(Pal.edge, 0.7F), accent, Math.max(lit, sel));
         PurpleCard.strokeRounded(ctx, tx, top, tx + tw, top + th, PurpleCard.radius(), edge, edge);
         ThemePreview.draw(ctx, def, p, tx + 3, top + 3, tw - 6, ThemePreview.HEIGHT);
         int textTop = top + ThemePreview.HEIGHT + 6;
         int nameRoom = tw - 10;
         if (sel > 0.01F) {
            Ui.glyph(ctx, Glyph.CHECK, tx + tw - 13, textTop, 8, Ui.alpha(Pal.accent, sel));
            nameRoom -= 12;
         }

         if (!def.builtIn) {
            int cw = Ui.chipWidth("Custom");
            Ui.chip(ctx, this.newTile, "Custom", tx + tw - 5 - cw - (sel > 0.01F ? 12 : 0), textTop + 10, cw, 11, false, false);
         }

         Ui.text(ctx, Ui.fit(def.name, nameRoom), tx + 5, textTop, active ? Pal.textStrong : Pal.title);
         Ui.text(ctx, Ui.fit(def.description, tw - 10 - (def.builtIn ? 0 : Ui.chipWidth("Custom") + 4)), tx + 5, textTop + 11, Pal.textDim);
         if (in) {
            Ui.hint = TILE_HINT.join(def, def.name, def.description.isEmpty() ? "" : " - ", def.description, "  (click: apply, right-click: more)");
         }
      }

      private void newTile(GuiGraphicsExtractor ctx, int tx, int ty, int tw, int th, boolean in) {
         float lit = Ui.hover(this.newTile, "tile", in);
         int fill = Ui.alpha(Pal.card, 0.5F + 0.5F * lit);
         PurpleCard.fillRounded(ctx, tx, ty, tx + tw, ty + th, PurpleCard.radius(), 15, fill, fill);
         int edge = Ui.mix(Pal.fade(Pal.edge, 0.5F), Pal.accent, lit);
         PurpleCard.strokeRounded(ctx, tx, ty, tx + tw, ty + th, PurpleCard.radius(), edge, edge);
         int cy = ty + th / 2 - 14;
         Ui.glyph(ctx, Glyph.PLUS, tx + tw / 2.0F - 6, cy, 12, Ui.mix(Pal.textDim, Pal.accent, lit));
         Ui.textCentered(ctx, "New theme", tx + tw / 2, cy + 17, Ui.mix(Pal.text, Pal.textStrong, lit));
         Ui.textCentered(ctx, Ui.fit("From a colour, or a copy", tw - 8), tx + tw / 2, cy + 28, Pal.textDim);
         if (in) {
            Ui.hint = "Make your own theme: from one accent colour, or a copy of the active theme.";
         }
      }

      @Override
      void click(int mx, int my, int button, boolean shift) {
         List<ThemeDef> all = Themes.all();
         int cols = columns(this.w);
         int tw = (this.w - (cols - 1) * GAP) / cols;
         int th = tileH();
         int col = (mx - this.x) / (tw + GAP);
         int row = (my - this.y) / (th + GAP);
         int i = row * cols + col;
         int tx = this.x + col * (tw + GAP);
         int ty = this.y + row * (th + GAP);
         if (col >= cols || i < 0 || i > all.size() || !Ui.in(mx, my, tx, ty, tw, th)) return;
         if (i == all.size()) {
            Popup.Menu menu = new Popup.Menu(this.newTile);
            menu.add("From the current accent colour", Glyph.PLUS, () -> {
               ThemeDef def = Themes.fromAccent(Pal.accent, Pal.light, "My theme");
               Themes.apply(def);
               SpecterScreen.open(ThemeEditorSheet.create(def));
            });
            menu.add("Copy of " + Themes.active().name, Glyph.LIST, () -> customize(Themes.active()));
            menu.add("Import from clipboard", Glyph.PLUS, ThemesSheet::importClipboard);
            menu.show(tx, ty + th / 2, tw, 14);
            return;
         }

         ThemeDef def = all.get(i);
         if (button == InputConstants.MOUSE_BUTTON_RIGHT) {
            menu(def, mx, my, 1, 1);
         } else {
            this.previewing = false;
            apply(def);
         }
      }
   }
}
