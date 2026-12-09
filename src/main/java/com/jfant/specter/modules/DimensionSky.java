package com.jfant.specter.modules;

import com.jfant.specter.SpecterClientAddon;
import com.jfant.specter.core.settings.DoubleSetting;
import com.jfant.specter.core.settings.EnumSetting;
import com.jfant.specter.core.settings.Setting;
import com.jfant.specter.core.settings.SettingGroup;
import com.jfant.specter.core.systems.modules.Module;
import net.minecraft.client.Minecraft;
import net.minecraft.world.attribute.EnvironmentAttribute;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.level.Level;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * Colour variants for the Nether and the End: the fog and sky colour you see, from presets (Nether: Ember, Soul, Warped,
 * Frost; End: Violet, Teal, Dusk). Works through the same environment attributes as Atmosphere, so there is no extra
 * render pass and it is safe with shader mods. The Overworld is Atmosphere's job. Only you see it.
 */
public class DimensionSky extends Module {
   private static DimensionSky instance;

   public enum NetherLook {
      Vanilla(null),
      Ember(new float[] {0.55F, 0.12F, 0.04F}),
      Soul(new float[] {0.10F, 0.32F, 0.42F}),
      Warped(new float[] {0.05F, 0.38F, 0.35F}),
      Frost(new float[] {0.45F, 0.60F, 0.75F});

      final float[] rgb;

      NetherLook(float[] rgb) {
         this.rgb = rgb;
      }
   }

   public enum EndLook {
      Vanilla(null),
      Violet(new float[] {0.30F, 0.10F, 0.45F}),
      Teal(new float[] {0.05F, 0.30F, 0.35F}),
      Dusk(new float[] {0.45F, 0.20F, 0.28F});

      final float[] rgb;

      EndLook(float[] rgb) {
         this.rgb = rgb;
      }
   }

   private final SettingGroup sgNether = this.settings.createGroup("Nether");
   private final SettingGroup sgEnd = this.settings.createGroup("End");
   private final Setting<NetherLook> nether = this.sgNether
      .add(new EnumSetting.Builder<NetherLook>().name("nether-look").description("The fog and sky colour in the Nether.").defaultValue(NetherLook.Ember).build());
   private final Setting<Double> netherStrength = this.sgNether
      .add(
         new DoubleSetting.Builder()
            .name("nether-strength")
            .description("How far the Nether colour goes from vanilla to the preset: 0 vanilla, 1 fully the preset.")
            .defaultValue(0.8)
            .range(0.0, 1.0)
            .sliderRange(0.0, 1.0)
            .build()
      );
   private final Setting<EndLook> end = this.sgEnd
      .add(new EnumSetting.Builder<EndLook>().name("end-look").description("The fog and sky colour in the End.").defaultValue(EndLook.Violet).build());
   private final Setting<Double> endStrength = this.sgEnd
      .add(
         new DoubleSetting.Builder()
            .name("end-strength")
            .description("How far the End colour goes from vanilla to the preset: 0 vanilla, 1 fully the preset.")
            .defaultValue(0.8)
            .range(0.0, 1.0)
            .sliderRange(0.0, 1.0)
            .build()
      );

   public DimensionSky() {
      super(SpecterClientAddon.VISUALS, "dimension-sky", "Colour variants for the Nether and the End fog and sky: ember, soul, warped, frost, violet, teal, dusk. Only you see it.");
      instance = this;
   }

   /** Called from the environment attribute probe for every attribute read. */
   @SuppressWarnings("unchecked")
   public static <V> V override(EnvironmentAttribute<V> attribute, V value) {
      DimensionSky self = instance;
      if (self == null || !self.isActive() || !(value instanceof Vector3fc base)) return value;
      if (attribute != EnvironmentAttributes.FOG_COLOR && attribute != EnvironmentAttributes.SKY_COLOR) return value;
      Minecraft mc = Minecraft.getInstance();
      if (mc.level == null) return value;

      float[] target;
      double strength;
      if (mc.level.dimension() == Level.NETHER) {
         target = self.nether.get().rgb;
         strength = self.netherStrength.get();
      } else if (mc.level.dimension() == Level.END) {
         target = self.end.get().rgb;
         strength = self.endStrength.get();
      } else {
         return value;
      }
      if (target == null || strength <= 0.0) return value;

      float t = (float)strength;
      return (V)new Vector3f(
         base.x() + (target[0] - base.x()) * t,
         base.y() + (target[1] - base.y()) * t,
         base.z() + (target[2] - base.z()) * t
      );
   }
}
