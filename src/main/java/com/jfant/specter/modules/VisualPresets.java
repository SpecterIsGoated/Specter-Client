package com.jfant.specter.modules;

import com.jfant.specter.SpecterClientAddon;
import com.jfant.specter.core.settings.EnumSetting;
import com.jfant.specter.core.settings.Setting;
import com.jfant.specter.core.settings.SettingGroup;
import com.jfant.specter.core.systems.modules.Module;
import com.jfant.specter.gui.theme.Param;
import com.jfant.specter.gui.theme.Themes;

/**
 * Kept only so old saves and binds still work: world looks are part of Themes now (Themes, "World look"). Switching this
 * on sets that world look and switches itself straight back off. Hidden from every module list.
 */
public class VisualPresets extends Module {
   private final SettingGroup sgGeneral = this.settings.getDefaultGroup();
   private final Setting<VisualPresets.Preset> preset = this.sgGeneral
      .add(
         new EnumSetting.Builder<VisualPresets.Preset>().name("preset")
            .description("The world look to switch to. World looks now live in Themes.")
            .defaultValue(VisualPresets.Preset.Christmas)
            .build()
      );

   public VisualPresets() {
      super(SpecterClientAddon.VISUALS, "visual-presets", "World Look", "Sets the World look from Themes (moved there).", new String[]{"world-look"});
      this.hiddenInGui = true;
   }

   @Override
   public void onActivate() {
      Param.Ambience look = this.preset.get().look;
      if (Themes.migratedWorldLookModule()) {
         Themes.setWorldLook(look);
      } else {
         Themes.migrateWorldLookModule(look);
      }
      this.mc.execute(() -> {
         if (this.isActive()) this.toggle();
      });
   }

   public static enum Preset {
      Christmas(Param.Ambience.Christmas),
      Tropical(Param.Ambience.Tropical),
      Coastal(Param.Ambience.Coastal),
      Cinematic(Param.Ambience.Cinematic);

      private final Param.Ambience look;

      private Preset(Param.Ambience look) {
         this.look = look;
      }

      @Override
      public String toString() {
         return this.look.title;
      }
   }
}
