package com.jfant.specter.pvp;

/** How careful the crystal and anchor macros are about their own blast. */
public enum Safety {
   Off("Off"),
   AntiSuicide("Anti-suicide"),
   Strict("Strict");

   private final String title;

   Safety(String title) {
      this.title = title;
   }

   /** Whether a blast of {@code damage} on you is acceptable: under the cap, and not lethal (with a margin) unless Off. */
   public boolean safe(float damage, float maxSelf, float healthWithAbsorption) {
      if (damage > maxSelf) return false;
      return switch (this) {
         case Off -> true;
         case AntiSuicide -> damage * BlastMath.SELF_SCALE + BlastMath.SELF_MARGIN < healthWithAbsorption;
         case Strict -> damage * 1.4F + 6.0F < healthWithAbsorption;
      };
   }

   @Override
   public String toString() {
      return this.title;
   }
}
