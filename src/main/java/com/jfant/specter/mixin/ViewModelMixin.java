package com.jfant.specter.mixin;

import com.jfant.specter.modules.ViewModel;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import org.spongepowered.asm.mixin.Mixin;

/** Wraps the first-person hands so View Model can move, scale and tilt them. Nothing but the pose stack is touched. */
@Mixin(FirstPersonHandsAndItemsRenderer.class)
public abstract class ViewModelMixin {
   @WrapMethod(method = "submitHandsWithItems")
   private void specter$viewModel(float partialTicks, PoseStack poseStack, SubmitNodeCollector collector, PlayerRenderState playerState,
                                  FirstPersonHandsAndItemsRenderState state, Operation<Void> original) {
      if (!ViewModel.active()) {
         original.call(partialTicks, poseStack, collector, playerState, state);
         return;
      }
      poseStack.pushPose();
      try {
         ViewModel.apply(poseStack);
         original.call(partialTicks, poseStack, collector, playerState, state);
      } finally {
         poseStack.popPose();
      }
   }
}
