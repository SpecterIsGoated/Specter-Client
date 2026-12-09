package com.jfant.specter.fx;

import com.jfant.specter.core.utils.player.ChatUtils;
import java.util.HashSet;
import java.util.Set;
import org.slf4j.Logger;

/**
 * Failure latch for one render effect. One exception used to switch every effect off until restart; now each effect has
 * its own guard that backs off and retries (5 s, then 10 s) and only gives up after three strikes. A guard that has
 * been quiet for two minutes forgets its strikes. Also holds the one-time "why is this off" notice for shader packs.
 */
public final class FxGuard {
   private static final int MAX_STRIKES = 3;
   private static final long FORGIVE_MS = 120_000L;
   private static final Set<String> SHADER_PACK_NOTED = new HashSet<>();

   private final String what;
   private final Logger log;
   private int strikes;
   private long retryAt;
   private long lastFailAt;
   private String lastError = "";

   public FxGuard(String what, Logger log) {
      this.what = what;
      this.log = log;
   }

   /** True when the effect may run this frame. */
   public boolean ok() {
      if (this.strikes == 0) return true;
      long now = System.currentTimeMillis();
      if (this.strikes < MAX_STRIKES && now - this.lastFailAt > FORGIVE_MS) {
         this.strikes = 0;
         return true;
      }
      return this.strikes < MAX_STRIKES && now >= this.retryAt;
   }

   public void fail(Throwable e) {
      long now = System.currentTimeMillis();
      this.strikes++;
      this.lastFailAt = now;
      this.retryAt = now + 5000L * this.strikes;
      this.lastError = e.getClass().getSimpleName() + (e.getMessage() == null ? "" : ": " + e.getMessage());
      if (this.strikes >= MAX_STRIKES) {
         this.log.error("Specter {} failed {} times and is off until restart.", this.what, this.strikes, e);
      } else {
         this.log.error("Specter {} hit an error (strike {} of {}), retrying shortly.", this.what, this.strikes, MAX_STRIKES, e);
      }
   }

   /** Why this effect is not drawing, or an empty string when it is fine. */
   public String status() {
      if (this.strikes >= MAX_STRIKES) return this.what + " is off after repeated errors (" + this.lastError + "). Restart the game to retry.";
      if (this.strikes > 0) return this.what + " hit an error and will retry (" + this.lastError + ").";
      return "";
   }

   /**
    * Call when the effect wants to draw but a shader pack is active. Tells the player once per pack session why nothing
    * is happening. {@code blocked} false clears the note so it shows again the next time a pack is switched on.
    */
   public static boolean shaderPackBlocks(String feature, boolean blocked) {
      if (!blocked) {
         SHADER_PACK_NOTED.remove(feature);
         return false;
      }
      if (SHADER_PACK_NOTED.add(feature)) {
         ChatUtils.warning("%s is off while a shader pack (Iris) is active, because the pack replaces the world render. Turn the shader pack off to use it.", feature);
      }
      return true;
   }
}
