package com.jfant.specter.pvp;

import com.jfant.specter.core.SpecterCore;
import com.jfant.specter.core.systems.friends.Friends;
import com.jfant.specter.modules.CombatSettings;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Who counts as a target. The policy (players, mobs, invisible, armourless, priority) is the Combat page's. */
public final class Targets {
   private static final long LAST_HIT_MS = 5000L;
   private static int lastHitId = -1;
   private static long lastHitAt;
   // current() is asked for by several cards and macros each frame; one answer per tick and range
   private static int cachedTick = -1;
   private static double cachedRange;
   private static Player cached;

   private Targets() {
   }

   public static boolean enemy(Entity entity) {
      if (!(entity instanceof Player player && player != SpecterCore.mc.player)) {
         return false;
      } else {
         return player.isAlive() && !player.isCreative() && !player.isSpectator() ? !Friends.get().isFriend(player) : false;
      }
   }

   /** The Combat page's rules: players / mobs, invisible and armourless allowed or not. */
   public static boolean fightable(Entity entity) {
      if (!(entity instanceof LivingEntity living) || !living.isAlive()) return false;
      if (entity.isInvisible() && !CombatSettings.invisible()) return false;
      if (CombatSettings.players() && enemy(entity)) {
         return CombatSettings.armourless() || armoured(living);
      }
      return CombatSettings.hostiles() && entity instanceof Enemy;
   }

   public static boolean fightable(Entity entity, boolean players, boolean hostiles) {
      return players && enemy(entity) ? true : hostiles && entity instanceof Enemy && entity instanceof LivingEntity living && living.isAlive();
   }

   public static boolean armoured(LivingEntity entity) {
      return !entity.getItemBySlot(EquipmentSlot.HEAD).isEmpty()
         || !entity.getItemBySlot(EquipmentSlot.CHEST).isEmpty()
         || !entity.getItemBySlot(EquipmentSlot.LEGS).isEmpty()
         || !entity.getItemBySlot(EquipmentSlot.FEET).isEmpty();
   }

   /** Armour points worn, as a plain count of the pieces' defence (lower = easier to hurt). */
   public static double armourPoints(LivingEntity entity) {
      return entity.getArmorValue();
   }

   /**
    * Sort key under the Combat page's priority mode, lower is better. {@code angle} is the angle off the crosshair in
    * degrees, {@code distance} the distance in blocks.
    */
   public static double rank(LivingEntity entity, double angle, double distance) {
      return switch (CombatSettings.priority()) {
         case Crosshair -> angle;
         case Closest -> distance;
         case LowestHealth -> health(entity);
         case LowestArmour -> armourPoints(entity) * 100.0 + angle;
      };
   }

   public static void hit(Entity entity) {
      if (enemy(entity)) {
         lastHitId = entity.getId();
         lastHitAt = System.currentTimeMillis();
         CombatState.dealt(entity);
      }
   }

   @Nullable
   public static Player current(Vec3 around, double range) {
      if (SpecterCore.mc.level == null || SpecterCore.mc.player == null) {
         return null;
      } else {
         int tick = SpecterCore.mc.player.tickCount;
         if (tick == cachedTick && range == cachedRange) return cached;
         Player found = System.currentTimeMillis() - lastHitAt < LAST_HIT_MS
               && SpecterCore.mc.level.getEntity(lastHitId) instanceof Player last
               && enemy(last)
               && last.position().distanceTo(around) <= range
            ? last
            : nearest(around, range);
         cachedTick = tick;
         cachedRange = range;
         cached = found;
         return found;
      }
   }

   @Nullable
   public static Player nearest(Vec3 around, double range) {
      if (SpecterCore.mc.level == null) {
         return null;
      } else {
         Player best = null;
         double bestDistance = range * range;

         for (Player player : SpecterCore.mc.level.players()) {
            if (enemy(player)) {
               double distance = player.position().distanceToSqr(around);
               if (distance <= bestDistance) {
                  best = player;
                  bestDistance = distance;
               }
            }
         }

         return best;
      }
   }

   public static float health(LivingEntity entity) {
      return entity.getHealth() + entity.getAbsorptionAmount();
   }

   public static void reset() {
      lastHitId = -1;
      lastHitAt = 0L;
      cachedTick = -1;
      cached = null;
      CombatState.reset();
      AimArbiter.reset();
   }
}
