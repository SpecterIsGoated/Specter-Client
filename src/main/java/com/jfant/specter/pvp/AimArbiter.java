package com.jfant.specter.pvp;

/**
 * One owner of the camera. Aim modules announce that they are steering; a lower priority module that sees a higher one
 * announced in the last moments stands down, so two aim modules never add their turns together. Order of the modules
 * inside a frame does not matter.
 */
public final class AimArbiter {
   /**
    * Higher wins: ASSIST < AIMBOT < the holds. Crystal and Anchor each keep their crosshair hold in their own slot
    * (HOLD, HOLD_ANCHOR), so one macro releasing its hold never clears the other's while both are held.
    */
   public enum Priority {
      ASSIST,
      AIMBOT,
      HOLD,
      HOLD_ANCHOR
   }

   private static final long WINDOW_NS = 160_000_000L;
   private static final long[] last = new long[Priority.values().length];

   private AimArbiter() {
   }

   /** Call each frame (or tick, for HOLD) while this priority is steering or about to. */
   public static void engage(Priority who) {
      last[who.ordinal()] = System.nanoTime();
   }

   public static void disengage(Priority who) {
      last[who.ordinal()] = 0L;
   }

   /** True when something of higher priority has the camera. */
   public static boolean denied(Priority who) {
      long now = System.nanoTime();
      for (int i = who.ordinal() + 1; i < last.length; i++) {
         if (last[i] != 0L && now - last[i] < WINDOW_NS) return true;
      }
      return false;
   }

   public static void reset() {
      java.util.Arrays.fill(last, 0L);
   }
}
