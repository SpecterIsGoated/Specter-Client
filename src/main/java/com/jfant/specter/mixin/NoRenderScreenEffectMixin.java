package com.jfant.specter.mixin;

import com.jfant.specter.modules.NoRender;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.ScreenEffectRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** No Render: fire, water and in-block overlays drawn in front of the camera. */
@Mixin(ScreenEffectRenderer.class)
public abstract class NoRenderScreenEffectMixin {
   @Inject(method = "submitFire", at = @At("HEAD"), cancellable = true)
   private static void specter$noFire(PoseStack pose, SubmitNodeCollector collector, TextureAtlasSprite sprite, CallbackInfo ci) {
      if (NoRender.hideFire()) ci.cancel();
   }

   @Inject(method = "submitWater", at = @At("HEAD"), cancellable = true)
   private static void specter$noWater(PlayerRenderState.WaterOverlay overlay, PoseStack pose, SubmitNodeCollector collector, CallbackInfo ci) {
      if (NoRender.hideWater()) ci.cancel();
   }

   @Inject(method = "submitBlockSprite", at = @At("HEAD"), cancellable = true)
   private static void specter$noInBlock(Identifier atlas, float u0, float v0, float u1, float v1, PoseStack pose, SubmitNodeCollector collector, int tint, CallbackInfo ci) {
      if (NoRender.hideInBlock()) ci.cancel();
   }
}
