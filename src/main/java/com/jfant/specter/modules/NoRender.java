package com.jfant.specter.modules;

import com.jfant.specter.SpecterClientAddon;
import com.jfant.specter.core.settings.BoolSetting;
import com.jfant.specter.core.settings.Setting;
import com.jfant.specter.core.settings.SettingGroup;
import com.jfant.specter.core.systems.modules.Module;

/**
 * Hides view-blocking overlays and effects on your own screen: fire, underwater and in-block overlays, the vignette,
 * portal swirl, pumpkin and powder-snow blur. Nothing is changed for anyone else.
 */
public class NoRender extends Module {
   private static NoRender instance;

   private final SettingGroup sgOverlays = this.settings.createGroup("Overlays");
   private final Setting<Boolean> fire = this.sgOverlays
      .add(new BoolSetting.Builder().name("fire").description("Hide the fire on the edge of your screen when you burn.").defaultValue(true).build());
   private final Setting<Boolean> water = this.sgOverlays
      .add(new BoolSetting.Builder().name("underwater").description("Hide the blue tint overlay when your head is in water.").defaultValue(true).build());
   private final Setting<Boolean> inBlock = this.sgOverlays
      .add(new BoolSetting.Builder().name("in-block").description("Hide the dark overlay when your head is inside a block.").defaultValue(true).build());
   private final Setting<Boolean> vignette = this.sgOverlays
      .add(new BoolSetting.Builder().name("vignette").description("Hide the darkened screen corners.").defaultValue(true).build());
   private final Setting<Boolean> portal = this.sgOverlays
      .add(new BoolSetting.Builder().name("portal").description("Hide the purple swirl while you stand in a Nether portal.").defaultValue(true).build());
   private final Setting<Boolean> blur = this.sgOverlays
      .add(new BoolSetting.Builder().name("pumpkin-and-snow").description("Hide the carved pumpkin and powder snow screen overlays.").defaultValue(true).build());

   public NoRender() {
      super(SpecterClientAddon.VISUALS, "no-render", "Hides screen overlays that block your view: fire, underwater, in-block, vignette, portal, pumpkin and powder snow. Only you see it.");
      instance = this;
   }

   private static boolean on(java.util.function.Function<NoRender, Setting<Boolean>> pick) {
      NoRender self = instance;
      return self != null && self.isActive() && pick.apply(self).get();
   }

   public static boolean hideFire() {
      return on(n -> n.fire);
   }

   public static boolean hideWater() {
      return on(n -> n.water);
   }

   public static boolean hideInBlock() {
      return on(n -> n.inBlock);
   }

   public static boolean hideVignette() {
      return on(n -> n.vignette);
   }

   public static boolean hidePortal() {
      return on(n -> n.portal);
   }

   public static boolean hideBlur() {
      return on(n -> n.blur);
   }
}
