package com.jfant.specter.pvp;

import com.jfant.specter.core.SpecterCore;

/**
 * Who may touch the hotbar and who may click this tick. Successor of ActionClaim: every claim now has a priority, so an
 * emergency totem refill can take the hotbar and the tick from a crystal macro, and a claim that is never refreshed
 * expires instead of blocking the others for ever.
 */
public final class ActionClaim {
   /** Higher wins. EMERGENCY (totem refill) > MACRO (crystal / anchor) > REACTIVE (swaps, throws) > CONVENIENCE (tools). */
   public enum Priority {
      CONVENIENCE,
      REACTIVE,
      MACRO,
      EMERGENCY
   }

   /** Player ticks a claim lasts without being refreshed. */
   public static final int TIMEOUT_TICKS = 40;

   private static Object owner;
   private static Priority ownerPriority = Priority.CONVENIENCE;
   private static int ownerAt;
   private static int actedAge = -1;
   private static Priority actedPriority = Priority.CONVENIENCE;

   private ActionClaim() {
   }

   private static int now() {
      return SpecterCore.mc.player == null ? 0 : SpecterCore.mc.player.tickCount;
   }

   private static void expire() {
      // a negative age means a new player entity (respawn, dimension change): its tickCount restarted from 0
      if (owner != null && (now() - ownerAt > TIMEOUT_TICKS || now() < ownerAt)) {
         owner = null;
      }
   }

   public static boolean acquire(Object who) {
      return acquire(who, Priority.REACTIVE);
   }

   /** Takes (or refreshes) the hotbar. A higher priority takes it from a lower one. */
   public static boolean acquire(Object who, Priority priority) {
      expire();
      if (owner == null || owner == who || priority.ordinal() > ownerPriority.ordinal()) {
         owner = who;
         ownerPriority = priority;
         ownerAt = now();
         return true;
      }
      return false;
   }

   public static void release(Object who) {
      if (owner == who) {
         owner = null;
      }
   }

   public static boolean heldByOther(Object who) {
      expire();
      return owner != null && owner != who;
   }

   public static boolean free(Object who) {
      return !heldByOther(who);
   }

   public static void claimTick() {
      claimTick(Priority.REACTIVE);
   }

   public static void claimTick(Priority priority) {
      if (SpecterCore.mc.player != null) {
         actedAge = SpecterCore.mc.player.tickCount;
         actedPriority = priority;
      }
   }

   public static boolean actedThisTick() {
      if (SpecterCore.mc.player != null && SpecterCore.mc.player.tickCount < actedAge) actedAge = -1; // new player entity
      return SpecterCore.mc.player != null && actedAge == SpecterCore.mc.player.tickCount;
   }

   /** Nothing clicked yet this tick, or only something of lower priority did. */
   public static boolean canClick(Priority priority) {
      return !actedThisTick() || priority.ordinal() > actedPriority.ordinal();
   }

   public static void reset() {
      owner = null;
      actedAge = -1;
   }
}
