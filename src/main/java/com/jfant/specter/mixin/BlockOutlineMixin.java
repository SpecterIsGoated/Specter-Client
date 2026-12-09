package com.jfant.specter.mixin;

import com.jfant.specter.modules.BlockHighlight;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import com.mojang.blaze3d.vertex.PoseStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Block Highlight replaces the game's own black block outline. Head-of-method cancel, so other mods still run. */
@Mixin(LevelRenderer.class)
public abstract class BlockOutlineMixin {
   @Inject(method = "submitBlockOutline", at = @At("HEAD"), cancellable = true, require = 0)
   private void specter$noVanillaOutline(PoseStack poseStack, SubmitNodeCollector collector, LevelRenderState state, CallbackInfo ci) {
      if (BlockHighlight.hidesVanilla()) ci.cancel();
   }
}
