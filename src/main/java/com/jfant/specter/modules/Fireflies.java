package com.jfant.specter.modules;

import com.jfant.specter.SpecterClientAddon;
import com.jfant.specter.core.events.world.TickEvent;
import com.jfant.specter.core.settings.BoolSetting;
import com.jfant.specter.core.settings.IntSetting;
import com.jfant.specter.core.settings.Setting;
import com.jfant.specter.core.settings.SettingGroup;
import com.jfant.specter.core.systems.modules.Module;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Fireflies on warm nights: a few of the game's own firefly particles drift above grass, ferns and leaves near you.
 * The particles are vanilla's (pooled, capped and drawn by the particle engine, so Sodium and shader packs treat them
 * like any other), spawned at a low steady rate, only after dark and not in rain. Only you see them.
 */
public class Fireflies extends Module {
   private final SettingGroup sgGeneral = this.settings.getDefaultGroup();
   private final Setting<Integer> perSecond = this.sgGeneral
      .add(new IntSetting.Builder().name("density").description("New fireflies a second. A few is plenty; each lives for several seconds.").defaultValue(3).range(1, 10).sliderRange(1, 8).build());
   private final Setting<Integer> radius = this.sgGeneral
      .add(new IntSetting.Builder().name("radius").description("How far around you they appear, in blocks.").defaultValue(14).range(6, 28).sliderRange(6, 24).build());
   private final Setting<Boolean> anyTime = this.sgGeneral
      .add(new BoolSetting.Builder().name("also-by-day").description("Also in daylight (they are much less magical).").defaultValue(false).build());

   private int cooldown;

   public Fireflies() {
      super(SpecterClientAddon.VISUALS, "fireflies", "A few glowing fireflies drifting over grass and leaves near you after dark, using the game's own firefly particles. Only you see them.");
   }

   @EventHandler
   private void onTick(TickEvent.Post event) {
      LocalPlayer player = this.mc.player;
      if (player == null || this.mc.level == null) return;
      if (!this.mc.level.dimensionType().hasSkyLight() || this.mc.level.isRaining()) return;
      if (!this.anyTime.get() && !this.mc.level.isDarkOutside()) return;
      // density is per second; a try every 4 ticks keeps the spawn work tiny
      if (++this.cooldown < 4) return;
      this.cooldown = 0;
      RandomSource random = this.mc.level.getRandom();
      int tries = Math.max(1, Math.round(this.perSecond.get() / 5.0F + random.nextFloat()));
      int r = this.radius.get();
      BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
      for (int t = 0; t < tries; t++) {
         int x = player.getBlockX() + random.nextInt(r * 2 + 1) - r;
         int z = player.getBlockZ() + random.nextInt(r * 2 + 1) - r;
         int y = player.getBlockY() + random.nextInt(9) - 4;
         // find a plant-covered ground just below this spot: a couple of blocks of air over grass, ferns or leaves
         for (int dy = 0; dy < 4; dy++) {
            pos.set(x, y - dy, z);
            BlockState below = this.mc.level.getBlockState(pos);
            if (isCover(below) && this.mc.level.getBlockState(pos.above()).isAir() && this.mc.level.getBlockState(pos.above(2)).isAir()) {
               this.mc.level.addParticle(ParticleTypes.FIREFLY, x + 0.5, pos.getY() + 1.2 + random.nextDouble() * 1.5, z + 0.5, 0.0, 0.0, 0.0);
               break;
            }
         }
      }
   }

   private static boolean isCover(BlockState state) {
      return state.is(Blocks.GRASS_BLOCK) || state.is(BlockTags.LEAVES) || state.is(Blocks.FERN) || state.is(Blocks.TALL_GRASS) || state.is(Blocks.SHORT_GRASS) || state.is(BlockTags.FLOWERS);
   }
}
