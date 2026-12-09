package com.jfant.specter.gui.screen;

import com.jfant.specter.core.settings.BoolSetting;
import com.jfant.specter.core.settings.ColorSetting;
import com.jfant.specter.core.settings.DoubleSetting;
import com.jfant.specter.core.settings.EnumSetting;
import com.jfant.specter.core.settings.Setting;
import com.jfant.specter.core.settings.SettingGroup;
import com.jfant.specter.core.settings.Settings;
import com.jfant.specter.core.settings.StringSetting;
import com.jfant.specter.core.utils.render.color.SettingColor;
import com.jfant.specter.gui.theme.Palette;
import com.jfant.specter.gui.theme.Param;
import com.jfant.specter.gui.theme.ThemeDef;
import com.jfant.specter.gui.theme.Themes;
import com.jfant.specter.gui.theme.Token;
import com.jfant.specter.render.Glyph;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The theme editor: a generated Settings object (one colour per token, one control per param) shown in the same
 * SettingsPanel as module settings. Edits apply live; the modified dot means "this theme overrides it".
 */
final class ThemeEditorSheet {
   private final ThemeDef def;
   private final ThemeDef snapshot;
   private final Map<Setting<?>, Token> tokens = new IdentityHashMap<>();
   private final Map<Setting<?>, Param> params = new IdentityHashMap<>();
   private final Palette resolved = new Palette();
   private boolean syncing;

   private ThemeEditorSheet(ThemeDef def) {
      this.def = def;
      this.snapshot = new ThemeDef(def.id, def.name, def.description, false, def.base);
      this.snapshot.copyFrom(def);
   }

   static Sheet create(ThemeDef def) {
      return new ThemeEditorSheet(def).build();
   }

   private static String settingName(String title) {
      return title.toLowerCase(Locale.ROOT).replace(' ', '-').replace("(", "").replace(")", "");
   }

   private Sheet build() {
      Themes.resolve(this.def, this.resolved);
      Settings settings = new Settings();
      SettingGroup about = settings.createGroup("Theme", true);
      about.add(new StringSetting.Builder()
         .name("name")
         .description("The theme's name in the list.")
         .defaultValue(this.def.name)
         .onChanged(v -> {
            if (!v.isBlank()) Themes.rename(this.def, v);
         })
         .build());
      this.param(about, Param.LIGHT);
      SettingGroup base = settings.createGroup("Base colours", true);
      for (int i = 0; i < Token.BASE_COUNT; i++) this.color(base, Token.ALL[i]);
      SettingGroup effects = settings.createGroup("Shape and effects", true);
      for (Param p : Param.ALL) {
         if (p != Param.LIGHT) this.param(effects, p);
      }

      for (Token.Group g : Token.Group.values()) {
         SettingGroup group = null;
         for (Token t : Token.ALL) {
            if (t.ordinal() < Token.BASE_COUNT || t.group != g) continue;
            if (group == null) group = settings.createGroup(g.title, false);
            this.color(group, t);
         }
      }

      List<Card> extras = new ArrayList<>();
      extras.add(new ButtonCard("Generate from accent", "Rebuilds every colour from this theme's accent (the base colours and all overrides are replaced).", false, () -> {
         Themes.regenerate(this.def, this.resolved.get(Token.ACCENT), this.resolved.flag(Param.LIGHT));
         this.sync();
         SpecterScreen.notify("Generated " + this.def.name + " from its accent.");
      }));
      extras.add(new ButtonCard("Revert changes", "Puts the theme back as it was when this editor opened.", true, () -> {
         Themes.restore(this.def, this.snapshot);
         this.sync();
         SpecterScreen.notify("Reverted " + this.def.name + ".");
      }));
      Page page = new Page(this.def, "Editing: " + this.def.name, "Changes show live and save by themselves. A dot marks what this theme sets itself; right-click to go back to the derived colour.", settings, null, null, extras);
      page.modified = this::overridden;
      page.back = () -> SpecterScreen.open(ThemesSheet.create());
      page.menu = menu -> {
         menu.add("Copy share code", Glyph.LIST, () -> ThemesSheet.exportTheme(this.def, true));
         menu.add("Copy as JSON", Glyph.LIST, () -> ThemesSheet.exportTheme(this.def, false));
      };
      return new Sheet(List.of(page), Sheet.MAX_W);
   }

   private boolean overridden(Setting<?> s) {
      Token t = this.tokens.get(s);
      if (t != null) return this.def.has(t);
      Param p = this.params.get(s);
      return p != null && this.def.has(p);
   }

   /** The value a token or param has without this theme's own override. */
   private Palette without(Token t, Param p) {
      ThemeDef tmp = new ThemeDef(this.def.id, this.def.name, this.def.description, false, this.def.base);
      tmp.copyFrom(this.def);
      if (t != null) tmp.clearColor(t);
      if (p != null) tmp.clearParam(p);
      return Themes.resolve(tmp, new Palette());
   }

   private void color(SettingGroup group, Token t) {
      int fallback = this.without(t, null).get(t);
      ColorSetting s = group.add(new ColorSetting.Builder()
         .name(settingName(t.title))
         .description(t.advanced ? t.title + " (advanced: derived from the base colours unless set)." : t.title + ".")
         .defaultValue(new SettingColor(fallback))
         .onChanged(v -> {
            if (this.syncing) return;
            int argb = v.getPacked();
            if (argb == this.without(t, null).get(t)) {
               Themes.resetToken(this.def, t);
            } else {
               Themes.edit(this.def, t, argb);
            }

            this.sync();
         })
         .build());
      this.tokens.put(s, t);
      this.syncing = true;
      s.set(new SettingColor(this.resolved.get(t)));
      this.syncing = false;
   }

   @SuppressWarnings({"unchecked", "rawtypes"})
   private void param(SettingGroup group, Param p) {
      Palette fallback = this.without(null, p);
      Setting<?> s;
      switch (p.kind) {
         case FLOAT -> s = group.add(new DoubleSetting.Builder()
            .name(settingName(p.title))
            .description(p.title + ".")
            .defaultValue(fallback.param(p))
            .range(p.min, p.max)
            .sliderRange(p.min, p.max)
            .decimalPlaces(p.max <= 2 ? 2 : 0)
            .onChanged(v -> this.param(p, v))
            .build());
         case BOOL -> s = group.add(new BoolSetting.Builder()
            .name(settingName(p.title))
            .description(p.title + ".")
            .defaultValue(fallback.flag(p))
            .onChanged(v -> this.param(p, v ? 1 : 0))
            .build());
         default -> {
            Enum<?>[] choices = p.choices();
            s = group.add(enumSetting(settingName(p.title), p.title + ".", choices[Math.clamp((int)fallback.param(p), 0, choices.length - 1)], v -> this.param(p, v.ordinal())));
         }
      }

      this.params.put(s, p);
      this.syncing = true;
      switch (p.kind) {
         case FLOAT -> ((Setting<Double>)s).set((double)this.resolved.param(p));
         case BOOL -> ((Setting<Boolean>)s).set(this.resolved.flag(p));
         default -> {
            Enum<?>[] choices = p.choices();
            ((Setting)s).set(choices[Math.clamp((int)this.resolved.param(p), 0, choices.length - 1)]);
         }
      }

      this.syncing = false;
   }

   private static <E extends Enum<?>> EnumSetting<E> enumSetting(String name, String description, E def, java.util.function.Consumer<E> onChanged) {
      return new EnumSetting.Builder<E>().name(name).description(description).defaultValue(def).onChanged(onChanged).build();
   }

   private void param(Param p, double v) {
      if (this.syncing) return;
      double fallback = this.without(null, p).param(p);
      if (Math.abs(v - fallback) < 1e-4) {
         Themes.resetParam(this.def, p);
      } else {
         Themes.editParam(this.def, p, v);
      }

      this.sync();
   }

   /** Shows the derived values again after a change (base colours feed most other tokens). */
   @SuppressWarnings({"unchecked", "rawtypes"})
   private void sync() {
      Themes.resolve(this.def, this.resolved);
      this.syncing = true;
      try {
         for (Map.Entry<Setting<?>, Token> e : this.tokens.entrySet()) {
            int now = this.resolved.get(e.getValue());
            ColorSetting s = (ColorSetting)e.getKey();
            if (s.get().getPacked() != now) s.set(new SettingColor(now));
         }

         for (Map.Entry<Setting<?>, Param> e : this.params.entrySet()) {
            Param p = e.getValue();
            Setting<?> s = e.getKey();
            switch (p.kind) {
               case FLOAT -> {
                  double now = this.resolved.param(p);
                  if (Math.abs(((Setting<Double>)s).get() - now) > 1e-4) ((Setting<Double>)s).set(now);
               }
               case BOOL -> {
                  boolean now = this.resolved.flag(p);
                  if (((Setting<Boolean>)s).get() != now) ((Setting<Boolean>)s).set(now);
               }
               default -> {
                  Enum<?>[] choices = p.choices();
                  Enum<?> now = choices[Math.clamp((int)this.resolved.param(p), 0, choices.length - 1)];
                  if (((Setting)s).get() != now) ((Setting)s).set(now);
               }
            }
         }
      } finally {
         this.syncing = false;
      }
   }
}
