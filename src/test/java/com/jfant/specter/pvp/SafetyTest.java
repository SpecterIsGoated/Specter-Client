package com.jfant.specter.pvp;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SafetyTest {
   @Test
   void capAlwaysApplies() {
      assertFalse(Safety.Off.safe(10.0F, 8.0F, 20.0F));
      assertTrue(Safety.Off.safe(8.0F, 8.0F, 20.0F));
   }

   @Test
   void antiSuicideKeepsAMargin() {
      assertTrue(Safety.Off.safe(19.0F, 36.0F, 20.0F));
      assertFalse(Safety.AntiSuicide.safe(19.0F, 36.0F, 20.0F));
      assertTrue(Safety.AntiSuicide.safe(10.0F, 36.0F, 20.0F));
   }

   @Test
   void strictIsStricterThanAntiSuicide() {
      assertTrue(Safety.AntiSuicide.safe(12.0F, 36.0F, 20.0F));
      assertFalse(Safety.Strict.safe(12.0F, 36.0F, 20.0F));
   }
}
