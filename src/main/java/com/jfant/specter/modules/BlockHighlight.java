package com.jfant.specter.modules;

import com.jfant.specter.SpecterClientAddon;
import com.jfant.specter.core.events.render.Render3DEvent;
import com.jfant.specter.core.renderer.ShapeMode;
import com.jfant.specter.core.settings.BoolSetting;
import com.jfant.specter.core.settings.ColorSetting;
import com.jfant.specter.core.settings.DoubleSetting;
import com.jfant.specter.core.settings.EnumSetting;
import com.jfant.specter.core.settings.IntSetting;
import com.jfant.specter.core.settings.Setting;
import com.jfant.specter.core.settings.SettingGroup;
import com.jfant.specter.core.systems.modules.Module;
import com.jfant.specter.core.utils.render.color.Color;
import com.jfant.specter.core.utils.render.color.SettingColor;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A smooth highlight for the block you look at: the box glides from block to block instead of jumping, fades in and
 * out, and can be a gradient or rainbow, or just the face you are on. Drawn with the normal world renderer (lines and
 * quads), so it works with Sodium and shader packs. Only you see it.
 */
public class BlockHighlight extends Module {
   public enum Tint {
      Solid,
      Pulse,
      Rainbow
   }

   private static BlockHighlight instance;

   private final SettingGroup sgLook = this.settings.createGroup("Look");
   private final SettingGroup sgMotion = this.settings.createGroup("Motion");
   private final Setting<SettingColor> color = this.sgLook
      .add(new ColorSetting.Builder().name("color").description("The highlight colour.").defaultValue(new SettingColor(170, 110, 255, 255)).build());
   private final Setting<Tint> tint = this.sgLook
      .add(new EnumSetting.Builder<Tint>().name("tint").description("Solid: the colour. Pulse: it breathes. Rainbow: it cycles through every hue.").defaultValue(Tint.Pulse).build());
   private final Setting<Integer> fill = this.sgLook
      .add(new IntSetting.Builder().name("fill-opacity").description("How solid the fill is, in percent. 0 = outline only.").defaultValue(18).range(0, 100).sliderRange(0, 100).build());
   private final Setting<Integer> outline = this.sgLook
      .add(new IntSetting.Builder().name("outline-opacity").description("How solid the outline is, in percent.").defaultValue(90).range(0, 100).sliderRange(0, 100).build());
   private final Setting<Boolean> faceOnly = this.sgLook
      .add(new BoolSetting.Builder().name("face-only").description("Only the face you are looking at, not the whole block.").defaultValue(false).build());
   private final Setting<Boolean> mining = this.sgLook
      .add(new BoolSetting.Builder().name("mining-progress").description("While you break a block, the inside fills up from the middle as the block gives way.").defaultValue(true).build());
   private final Setting<Boolean> hideVanilla = this.sgLook
      .add(new BoolSetting.Builder().name("hide-vanilla-outline").description("Do not draw the game's own black block outline as well.").defaultValue(true).build());
   private final Setting<Double> glide = this.sgMotion
      .add(
         new DoubleSetting.Builder()
            .name("glide")
            .description("How quickly the box slides to the next block. Higher is snappier; 0 jumps straight there.")
            .defaultValue(18.0)
            .range(0.0, 60.0)
            .sliderRange(0.0, 40.0)
            .build()
      );
   private final Setting<Integer> fade = this.sgMotion
      .add(new IntSetting.Builder().name("fade-time").description("Milliseconds to fade in and out when you look at, or away from, a block.").defaultValue(120).range(0, 600).sliderRange(0, 400).build());

   private final double[] now = new double[6];
   private final double[] goal = new double[6];
   private float shown;
   private float progress;
   private long lastNs;
   private Direction face = Direction.UP;
   private final Color sideColor = new Color();
   private final Color lineColor = new Color();

   public BlockHighlight() {
      super(SpecterClientAddon.VISUALS, "block-highlight", "A smooth highlight for the block you look at: it glides between blocks, fades in and out, and can pulse or cycle colours. Only you see it.");
      instance = this;
   }

   /** Whether vanilla's own block outline should be skipped this frame. */
   public static boolean hidesVanilla() {
      BlockHighlight self = instance;
      return self != null && self.isActive() && self.hideVanilla.get();
   }

   @Override
   public void onDeactivate() {
      this.shown = 0.0F;
      this.progress = 0.0F;
      this.lastNs = 0L;
   }

   @EventHandler
   private void onRender3D(Render3DEvent event) {
      if (this.mc.level == null || this.mc.player == null) return;
      long ns = System.nanoTime();
      double dt = this.lastNs == 0L ? 0.0 : Math.min(0.1, (ns - this.lastNs) / 1.0E9);
      this.lastNs = ns;

      HitResult hit = this.mc.hitResult;
      boolean on = hit instanceof BlockHitResult block && hit.getType() == HitResult.Type.BLOCK;
      if (on) {
         BlockHitResult block = (BlockHitResult)hit;
         BlockPos pos = block.getBlockPos();
         BlockState state = this.mc.level.getBlockState(pos);
         VoxelShape shape = state.getShape(this.mc.level, pos);
         if (shape.isEmpty()) {
            on = false;
         } else {
            AABB box = shape.bounds();
            this.goal[0] = pos.getX() + box.minX;
            this.goal[1] = pos.getY() + box.minY;
            this.goal[2] = pos.getZ() + box.minZ;
            this.goal[3] = pos.getX() + box.maxX;
            this.goal[4] = pos.getY() + box.maxY;
            this.goal[5] = pos.getZ() + box.maxZ;
            this.face = block.getDirection();
         }
      }

      float step = this.fade.get() <= 0 ? 1.0F : (float)(dt * 1000.0 / this.fade.get());
      if (on) {
         if (this.shown <= 0.001F) System.arraycopy(this.goal, 0, this.now, 0, 6); // fading in: appear in place
         this.shown = Math.min(1.0F, this.shown + step);
         double k = this.glide.get() <= 0.0 ? 1.0 : 1.0 - Math.exp(-this.glide.get() * dt);
         for (int i = 0; i < 6; i++) this.now[i] += (this.goal[i] - this.now[i]) * k;
      } else {
         this.shown = Math.max(0.0F, this.shown - step);
      }

      // break progress arrives in tenths (destroy stage 0-9); ease toward it so the fill grows smoothly
      float wantProgress = 0.0F;
      if (this.mining.get() && on && this.mc.gameMode != null && this.mc.gameMode.isDestroying()) {
         wantProgress = Math.min(1.0F, (this.mc.gameMode.getDestroyStage() + 1) / 10.0F);
      }
      this.progress += (wantProgress - this.progress) * (float)(1.0 - Math.exp(-14.0 * dt));
      if (wantProgress == 0.0F && this.progress < 0.01F) this.progress = 0.0F;

      if (this.shown <= 0.001F) return;

      SettingColor base = this.color.get();
      int r = base.r, g = base.g, b = base.b;
      float pulse = 1.0F;
      switch (this.tint.get()) {
         case Pulse -> pulse = 0.65F + 0.35F * (float)Math.sin(System.currentTimeMillis() / 380.0);
         case Rainbow -> {
            int rgb = hue((System.currentTimeMillis() % 6000L) / 6000.0F);
            r = rgb >> 16 & 255;
            g = rgb >> 8 & 255;
            b = rgb & 255;
         }
         default -> {
         }
      }

      float fade = Math.max(0.0F, Math.min(1.0F, this.shown)) * pulse * (base.a / 255.0F);
      this.sideColor.set(r, g, b, Math.round(255 * fade * this.fill.get() / 100.0F));
      this.lineColor.set(r, g, b, Math.round(255 * fade * this.outline.get() / 100.0F));
      ShapeMode mode = this.fill.get() == 0 ? ShapeMode.Lines : this.outline.get() == 0 ? ShapeMode.Sides : ShapeMode.Both;
      double e = 0.002; // a hair outside the block so the fill does not z-fight with it
      double x1 = this.now[0] - e, y1 = this.now[1] - e, z1 = this.now[2] - e;
      double x2 = this.now[3] + e, y2 = this.now[4] + e, z2 = this.now[5] + e;
      if (!this.faceOnly.get()) {
         event.renderer.box(x1, y1, z1, x2, y2, z2, this.sideColor, this.lineColor, mode, 0);
         if (this.progress > 0.0F) this.drawProgress(event, x1, y1, z1, x2, y2, z2, r, g, b, fade);
      } else {
         switch (this.face) {
            case UP -> event.renderer.sideHorizontal(x1, y2, z1, x2, z2, this.sideColor, this.lineColor, mode);
            case DOWN -> event.renderer.sideHorizontal(x1, y1, z1, x2, z2, this.sideColor, this.lineColor, mode);
            case NORTH -> event.renderer.sideVertical(x1, y1, z1, x2, y2, z1, this.sideColor, this.lineColor, mode);
            case SOUTH -> event.renderer.sideVertical(x1, y1, z2, x2, y2, z2, this.sideColor, this.lineColor, mode);
            case WEST -> event.renderer.sideVertical(x1, y1, z1, x1, y2, z2, this.sideColor, this.lineColor, mode);
            case EAST -> event.renderer.sideVertical(x2, y1, z1, x2, y2, z2, this.sideColor, this.lineColor, mode);
         }
      }
   }

   private void drawProgress(Render3DEvent event, double x1, double y1, double z1, double x2, double y2, double z2, int r, int g, int b, float fade) {
      double cx = (x1 + x2) / 2.0, cy = (y1 + y2) / 2.0, cz = (z1 + z2) / 2.0;
      double k = this.progress;
      this.sideColor.set(r, g, b, Math.round(255 * Math.min(1.0F, fade * 0.55F + 0.2F * this.progress)));
      this.lineColor.set(r, g, b, 0);
      event.renderer.box(cx + (x1 - cx) * k, cy + (y1 - cy) * k, cz + (z1 - cz) * k, cx + (x2 - cx) * k, cy + (y2 - cy) * k, cz + (z2 - cz) * k, this.sideColor, this.lineColor, ShapeMode.Sides, 0);
   }

   /** Fully saturated colour for a hue between 0 and 1. */
   private static int hue(float h) {
      float x = h * 6.0F;
      int i = (int)x;
      float f = x - i;
      float q = 1.0F - f;
      float r, g, b;
      switch (i % 6) {
         case 0 -> { r = 1; g = f; b = 0; }
         case 1 -> { r = q; g = 1; b = 0; }
         case 2 -> { r = 0; g = 1; b = f; }
         case 3 -> { r = 0; g = q; b = 1; }
         case 4 -> { r = f; g = 0; b = 1; }
         default -> { r = 1; g = 0; b = q; }
      }
      return Math.round(r * 255) << 16 | Math.round(g * 255) << 8 | Math.round(b * 255);
   }
}
