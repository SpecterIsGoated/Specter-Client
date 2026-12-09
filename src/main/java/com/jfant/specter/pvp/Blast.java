package com.jfant.specter.pvp;

import com.jfant.specter.core.SpecterCore;
import com.jfant.specter.core.utils.entity.DamageUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

public final class Blast {
   // One answer per (target, spot, power, swap) per game tick: the previews ask for the same blast several times a tick
   private record Key(int target, double x, double y, double z, float power, long swapPos, BlockState swapState, int boxHash) {
   }

   private static final java.util.HashMap<Key, Float> CACHE = new java.util.HashMap<>();
   private static int cacheTick = -1;

   private Blast() {
   }

   public static void clearCache() {
      CACHE.clear();
      cacheTick = -1;
   }

   public static Vec3 crystalAt(BlockPos base) {
      return Vec3.atBottomCenterOf(base.above());
   }

   public static AABB crystalBox(BlockPos base) {
      return EntityTypes.END_CRYSTAL.getDimensions().makeBoundingBox(crystalAt(base));
   }

   public static float crystal(LivingEntity target, Vec3 at, @Nullable BlockPos base) {
      return damage(target, at, 6.0F, base, base == null ? null : Blocks.OBSIDIAN.defaultBlockState());
   }

   public static float anchor(LivingEntity target, BlockPos anchor) {
      return damage(target, Vec3.atCenterOf(anchor), 5.0F, anchor, Blocks.AIR.defaultBlockState());
   }

   public static boolean anchorsExplode(Level world) {
      return world.dimension() != Level.NETHER;
   }

   public static float damage(LivingEntity target, Vec3 at, float power, @Nullable BlockPos swapPos, @Nullable BlockState swapState) {
      if (target == null || SpecterCore.mc.level == null || SpecterCore.mc.player == null) return 0.0F;
      int tick = SpecterCore.mc.player.tickCount;
      if (tick != cacheTick) {
         CACHE.clear();
         cacheTick = tick;
      }
      Key key = new Key(target.getId(), at.x, at.y, at.z, power, swapPos == null ? Long.MIN_VALUE : swapPos.asLong(), swapState, target.getBoundingBox().hashCode());
      Float known = CACHE.get(key);
      if (known != null) return known;
      float value = compute(target, at, power, swapPos, swapState);
      if (CACHE.size() > 256) CACHE.clear();
      CACHE.put(key, value);
      return value;
   }

   private static float compute(LivingEntity target, Vec3 at, float power, @Nullable BlockPos swapPos, @Nullable BlockState swapState) {
      if (target != null && SpecterCore.mc.level != null) {
         if (!(target instanceof Player player && (player.isCreative() || player.isSpectator()))) {
            double distance = Math.sqrt(target.distanceToSqr(at));
            if (distance > power * 2.0) {
               return 0.0F;
            } else {
               double exposure = exposure(SpecterCore.mc.level, at, target.getBoundingBox(), swapPos, swapState);
               float raw = BlastMath.raw(power, distance, exposure);
               return raw <= 0.0F ? 0.0F : DamageUtils.calculateReductions(raw, target, SpecterCore.mc.level.damageSources().explosion(null));
            }
         } else {
            return 0.0F;
         }
      } else {
         return 0.0F;
      }
   }

   public static double exposure(Level world, Vec3 source, AABB box, @Nullable BlockPos swapPos, @Nullable BlockState swapState) {
      double dx = 1.0 / ((box.maxX - box.minX) * 2.0 + 1.0);
      double dy = 1.0 / ((box.maxY - box.minY) * 2.0 + 1.0);
      double dz = 1.0 / ((box.maxZ - box.minZ) * 2.0 + 1.0);
      double offsetX = (1.0 - Math.floor(1.0 / dx) * dx) / 2.0;
      double offsetZ = (1.0 - Math.floor(1.0 / dz) * dz) / 2.0;
      if (!(dx < 0.0) && !(dy < 0.0) && !(dz < 0.0)) {
         int seen = 0;
         int total = 0;

         for (double k = 0.0; k <= 1.0; k += dx) {
            for (double l = 0.0; l <= 1.0; l += dy) {
               for (double m = 0.0; m <= 1.0; m += dz) {
                  Vec3 point = new Vec3(Mth.lerp(k, box.minX, box.maxX) + offsetX, Mth.lerp(l, box.minY, box.maxY), Mth.lerp(m, box.minZ, box.maxZ) + offsetZ);
                  if (!blocked(world, point, source, swapPos, swapState)) {
                     seen++;
                  }

                  total++;
               }
            }
         }

         return total == 0 ? 0.0 : (double)seen / total;
      } else {
         return 0.0;
      }
   }

   /**
    * Whether anything solid stands between the sample point and the blast. The same walk through the blocks as
    * BlockGetter.traverseBlocks, written out so a sample ray allocates nothing (the vanilla call builds two lambdas and
    * a result for every one of the ~45 rays a blast preview casts).
    */
   private static boolean blocked(Level world, Vec3 from, Vec3 to, @Nullable BlockPos swapPos, @Nullable BlockState swapState) {
      if (from.equals(to)) return false;
      double endX = Mth.lerp(-1.0E-7, to.x, from.x);
      double endY = Mth.lerp(-1.0E-7, to.y, from.y);
      double endZ = Mth.lerp(-1.0E-7, to.z, from.z);
      double startX = Mth.lerp(-1.0E-7, from.x, to.x);
      double startY = Mth.lerp(-1.0E-7, from.y, to.y);
      double startZ = Mth.lerp(-1.0E-7, from.z, to.z);
      int x = Mth.floor(startX);
      int y = Mth.floor(startY);
      int z = Mth.floor(startZ);
      BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(x, y, z);
      if (hits(world, pos, from, to, swapPos, swapState)) return true;
      double dx = endX - startX;
      double dy = endY - startY;
      double dz = endZ - startZ;
      int sx = Mth.sign(dx);
      int sy = Mth.sign(dy);
      int sz = Mth.sign(dz);
      double stepX = sx == 0 ? Double.MAX_VALUE : sx / dx;
      double stepY = sy == 0 ? Double.MAX_VALUE : sy / dy;
      double stepZ = sz == 0 ? Double.MAX_VALUE : sz / dz;
      double tx = stepX * (sx > 0 ? 1.0 - Mth.frac(startX) : Mth.frac(startX));
      double ty = stepY * (sy > 0 ? 1.0 - Mth.frac(startY) : Mth.frac(startY));
      double tz = stepZ * (sz > 0 ? 1.0 - Mth.frac(startZ) : Mth.frac(startZ));
      while (tx <= 1.0 || ty <= 1.0 || tz <= 1.0) {
         if (tx < ty) {
            if (tx < tz) {
               x += sx;
               tx += stepX;
            } else {
               z += sz;
               tz += stepZ;
            }
         } else if (ty < tz) {
            y += sy;
            ty += stepY;
         } else {
            z += sz;
            tz += stepZ;
         }
         if (hits(world, pos.set(x, y, z), from, to, swapPos, swapState)) return true;
      }
      return false;
   }

   private static boolean hits(Level world, BlockPos pos, Vec3 from, Vec3 to, @Nullable BlockPos swapPos, @Nullable BlockState swapState) {
      BlockState state = swapPos != null && pos.equals(swapPos) ? swapState : world.getBlockState(pos);
      VoxelShape shape = state.getCollisionShape(world, pos);
      return shape.clip(from, to, pos) != null;
   }
}
