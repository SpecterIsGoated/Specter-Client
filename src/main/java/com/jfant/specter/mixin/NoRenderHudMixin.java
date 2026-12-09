package com.jfant.specter.mixin;

import com.jfant.specter.modules.NoRender;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** No Render: vignette, portal swirl and the pumpkin / powder snow overlays. */
@Mixin(Hud.class)
public abstract class NoRenderHudMixin {
   @Inject(method = "extractVignette", at = @At("HEAD"), cancellable = true)
   private void specter$noVignette(GuiGraphicsExtractor graphics, Entity camera, CallbackInfo ci) {
      if (NoRender.hideVignette()) ci.cancel();
   }

   @Inject(method = "extractPortalOverlay", at = @At("HEAD"), cancellable = true)
   private void specter$noPortal(GuiGraphicsExtractor graphics, float alpha, CallbackInfo ci) {
      if (NoRender.hidePortal()) ci.cancel();
   }

   @Inject(method = "extractTextureOverlay", at = @At("HEAD"), cancellable = true)
   private void specter$noBlur(GuiGraphicsExtractor graphics, Identifier texture, float alpha, CallbackInfo ci) {
      if (NoRender.hideBlur()) ci.cancel();
   }
}
