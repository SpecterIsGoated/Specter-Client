package com.jfant.specter.gui.theme;

import com.jfant.specter.core.settings.Setting;
import com.jfant.specter.core.systems.config.Config;
import com.jfant.specter.core.systems.modules.Module;
import com.jfant.specter.core.systems.modules.Modules;
import com.jfant.specter.festive.Season;
import com.jfant.specter.modules.Bioluminescence;
import com.jfant.specter.modules.ColorGrading;
import com.jfant.specter.modules.MarineLayer;
import com.jfant.specter.modules.Snowfall;
import java.util.ArrayList;
import java.util.List;

/**
 * The "World look" of a theme: switches world modules and season settings into a look and puts everything back when the
 * look changes or goes. (Formerly a module of its own; that module now only forwards here.)
 */
public final class ThemeAmbience {
   private static final List<Runnable> restore = new ArrayList<>();
   private static Param.Ambience applied = Param.Ambience.None;

   private ThemeAmbience() {
   }

   public static Param.Ambience applied() {
      return applied;
   }

   /** Switches to {@code look} (undoing the previous one first). None puts everything back. */
   public static void set(Param.Ambience look) {
      if (look == null) look = Param.Ambience.None;
      if (look == applied) return;
      if (Modules.get() == null || Config.get() == null) return;
      undo();
      apply(look);
   }

   private static void apply(Param.Ambience look) {
      restore.clear();
      applied = look;
      switch (look) {
         case Christmas -> {
            Config config = Config.get();
            change(config.season, Season.Christmas);
            change(config.guiSnow, true);
            Snowfall snow = Modules.get().get(Snowfall.class);
            set(snow, "where", Snowfall.Where.Both);
            turnOn(snow);
            ColorGrading grade = Modules.get().get(ColorGrading.class);
            set(grade, "look", ColorGrading.Look.Winter);
            turnOn(grade);
         }
         case Tropical -> {
            Bioluminescence glow = Modules.get().get(Bioluminescence.class);
            set(glow, "palette", Bioluminescence.Palette.Tide);
            turnOn(glow);
            MarineLayer fog = Modules.get().get(MarineLayer.class);
            set(fog, "preset", MarineLayer.Preset.Haze);
            turnOn(fog);
            ColorGrading grade = Modules.get().get(ColorGrading.class);
            set(grade, "look", ColorGrading.Look.Emerald);
            turnOn(grade);
         }
         case Coastal -> {
            MarineLayer fog = Modules.get().get(MarineLayer.class);
            set(fog, "preset", MarineLayer.Preset.Coastal);
            turnOn(fog);
            ColorGrading grade = Modules.get().get(ColorGrading.class);
            set(grade, "look", ColorGrading.Look.Film);
            turnOn(grade);
         }
         case Cinematic -> {
            ColorGrading grade = Modules.get().get(ColorGrading.class);
            set(grade, "look", ColorGrading.Look.Cinematic);
            turnOn(grade);
            MarineLayer fog = Modules.get().get(MarineLayer.class);
            set(fog, "preset", MarineLayer.Preset.Haze);
            turnOn(fog);
         }
         case None -> {
         }
      }
   }

   private static void undo() {
      for (int i = restore.size() - 1; i >= 0; i--) restore.get(i).run();
      restore.clear();
      applied = Param.Ambience.None;
   }

   private static <T> void change(Setting<T> setting, T value) {
      T before = setting.get();
      if (before == null || !before.equals(value)) {
         restore.add(() -> setting.set(before));
         setting.set(value);
      }
   }

   @SuppressWarnings("unchecked")
   private static <T> void set(Module module, String name, T value) {
      if (module == null) return;
      Setting<?> setting = module.settings.get(name);
      if (setting != null) change((Setting<T>)setting, value);
   }

   private static void turnOn(Module module) {
      if (module != null && !module.isActive()) {
         restore.add(() -> {
            if (module.isActive()) module.toggle();
         });
         module.toggle();
      }
   }
}
