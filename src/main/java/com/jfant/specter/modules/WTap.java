package com.jfant.specter.modules;

import com.jfant.specter.SpecterClientAddon;
import com.jfant.specter.core.events.entity.player.AttackEntityEvent;
import com.jfant.specter.core.events.world.TickEvent;
import com.jfant.specter.core.settings.BoolSetting;
import com.jfant.specter.core.settings.DoubleSetting;
import com.jfant.specter.core.settings.EnumSetting;
import com.jfant.specter.core.settings.IntSetting;
import com.jfant.specter.core.settings.Setting;
import com.jfant.specter.core.settings.SettingGroup;
import com.jfant.specter.core.systems.modules.Module;
import com.jfant.specter.core.utils.misc.input.Input;
import com.jfant.specter.pvp.Pace;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.world.entity.LivingEntity;

public class WTap extends Module {
   private final SettingGroup sgGeneral = this.settings.getDefaultGroup();
   private final Setting<WTap.Mode> mode = this.sgGeneral
      .add(
         ((EnumSetting.Builder)((EnumSetting.Builder)((EnumSetting.Builder)new EnumSetting.Builder().name("mode"))
                  .description("W Tap: let go of forward. S Tap: let go of forward and press back."))
               .defaultValue(WTap.Mode.WTap))
            .build()
      );
   private final Setting<Integer> hold = this.sgGeneral
      .add(
         new IntSetting.Builder()
            .name("hold")
            .description("Ticks the tap lasts, starting on the tick of the hit.")
            .defaultValue(1)
            .range(1, 3)
            .sliderRange(1, 3)
            .build()
      );
   private final Setting<Double> chance = this.sgGeneral
      .add(
         new DoubleSetting.Builder()
            .name("chance")
            .description("Percent of sprint hits that get a tap. Below 100 so not every single hit does.")
            .defaultValue(100.0)
            .range(0.0, 100.0)
            .sliderRange(0.0, 100.0)
            .build()
      );
   private int remaining;
   private boolean wasSprinting;

   // switch-back and debug are on the shared Combat page now
   {
      this.settings.removed("debug");
   }

   public WTap() {
      super(SpecterClientAddon.PVP, "w-tap", "After each sprint hit, lets go of W (or taps S) for a tick so your next hit is a sprint hit again.");
   }

   @Override
   public void onDeactivate() {
      if (this.remaining > 0) {
         this.restore();
      }

      this.remaining = 0;
   }

   @EventHandler
   private void onAttack(AttackEntityEvent event) {
      if (this.mc.player != null && event.entity instanceof LivingEntity) {
         if (this.mc.player.isSprinting() && !(this.mc.player.getAttackStrengthScale(0.5F) <= 0.9F) && Input.isPressed(this.mc.options.keyUp)) {
            if (!Pace.chance(this.chance.get())) {
               if (CombatSettings.debug()) {
                  this.info("No tap: chance.", new Object[0]);
               }
            } else {
               this.wasSprinting = true;
               this.remaining = this.hold.get();
               this.release();
               if (CombatSettings.debug()) {
                  this.info("Tap for %d tick%s.", new Object[]{this.remaining, this.remaining == 1 ? "" : "s"});
               }
            }
         } else {
            if (CombatSettings.debug()) {
               this.info("No tap: not a full sprint hit with forward held.", new Object[0]);
            }
         }
      }
   }

   @EventHandler
   private void onTick(TickEvent.Pre event) {
      if (this.remaining > 0) {
         this.remaining--;
         if (this.remaining != 0 && this.mc.gui.screen() == null) {
            this.release();
         } else {
            this.remaining = 0;
            this.restore();
            // players who start a sprint by tapping W twice would lose it with the tap: give it back
            if (this.wasSprinting && this.mc.player != null && this.mc.gui.screen() == null && Input.isPressed(this.mc.options.keyUp) && !this.mc.player.isUsingItem()) {
               this.mc.player.setSprinting(true);
            }

            this.wasSprinting = false;
         }
      }
   }

   private void release() {
      this.mc.options.keyUp.setDown(false);
      if (this.mode.get() == WTap.Mode.STap) {
         this.mc.options.keyDown.setDown(true);
      }
   }

   private void restore() {
      boolean free = this.mc.gui.screen() == null;
      this.mc.options.keyUp.setDown(free && Input.isPressed(this.mc.options.keyUp));
      this.mc.options.keyDown.setDown(free && Input.isPressed(this.mc.options.keyDown));
   }

   public static enum Mode {
      WTap("W Tap"),
      STap("S Tap");

      private final String title;

      private Mode(String title) {
         this.title = title;
      }

      @Override
      public String toString() {
         return this.title;
      }
   }
}
