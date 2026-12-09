package com.jfant.specter.mixin;

import com.jfant.specter.modules.Atmosphere;
import net.minecraft.world.attribute.EnvironmentAttribute;
import net.minecraft.world.attribute.EnvironmentAttributeProbe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({EnvironmentAttributeProbe.class})
public abstract class EnvironmentAttributeInterpolatorMixin {
   @Inject(
      method = {"getValue"},
      at = {@At("RETURN")},
      cancellable = true
   )
   private <V> void specter$atmosphere(EnvironmentAttribute<V> attribute, float tickProgress, CallbackInfoReturnable<V> cir) {
      if (Atmosphere.on()) {
         cir.setReturnValue(Atmosphere.override(attribute, (V)cir.getReturnValue()));
      }
      // Nether / End colour variants (Overworld is Atmosphere's)
      cir.setReturnValue(com.jfant.specter.modules.DimensionSky.override(attribute, cir.getReturnValue()));
      // Time Set's fog-distance
      float fog = com.jfant.specter.modules.TimeSet.fogScale();
      if (fog != 1.0F
         && (attribute == net.minecraft.world.attribute.EnvironmentAttributes.FOG_START_DISTANCE
            || attribute == net.minecraft.world.attribute.EnvironmentAttributes.FOG_END_DISTANCE
            || attribute == net.minecraft.world.attribute.EnvironmentAttributes.SKY_FOG_END_DISTANCE
            || attribute == net.minecraft.world.attribute.EnvironmentAttributes.CLOUD_FOG_END_DISTANCE)
         && cir.getReturnValue() instanceof Float distance) {
         cir.setReturnValue((V)(Float)(distance * fog));
      }
      // Skybox: far terrain fades into the picture's own horizon colour instead of a sky that is not there
      if (attribute == net.minecraft.world.attribute.EnvironmentAttributes.FOG_COLOR && com.jfant.specter.modules.Skyboxes.active()) {
         cir.setReturnValue((V)new org.joml.Vector3f(com.jfant.specter.sky.SkyboxRenderer.horizon()));
      }
   }
}
