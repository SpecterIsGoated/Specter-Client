package com.jfant.specter.modules;

import com.jfant.specter.SpecterClientAddon;
import com.jfant.specter.core.settings.BoolSetting;
import com.jfant.specter.core.settings.EnumSetting;
import com.jfant.specter.core.settings.Setting;
import com.jfant.specter.core.settings.SettingGroup;
import com.jfant.specter.core.systems.modules.Module;
import com.jfant.specter.core.systems.modules.Modules;

/**
 * The one Combat page: who the aim and attack modules may pick (players, mobs, invisible, armourless, in what order),
 * whether swaps give your slot back, and the shared debug switch. The module itself does nothing when switched on or
 * off; its settings are read by Aimbot, Aim Assist, Triggerbot, Crystal PvP, Anchor PvP, Mace Swap, Shield Breaker,
 * Spear Lunge and Key Throw.
 */
public class CombatSettings extends Module {
   public enum Priority {
      Crosshair("Closest to crosshair"),
      Closest("Closest to me"),
      LowestHealth("Lowest health"),
      LowestArmour("Lowest armour");

      private final String title;

      Priority(String title) {
         this.title = title;
      }

      @Override
      public String toString() {
         return this.title;
      }
   }

   private static CombatSettings instance;
   private final SettingGroup sgTargets = this.settings.createGroup("Targets");
   private final SettingGroup sgHotbar = this.settings.createGroup("Hotbar");
   private final SettingGroup sgDebug = this.settings.createGroup("Debug");
   private final Setting<Boolean> players = this.sgTargets
      .add(new BoolSetting.Builder().name("players").description("Aim and attack modules may pick players (never ones on your friends list).").defaultValue(true).build());
   private final Setting<Boolean> hostiles = this.sgTargets
      .add(new BoolSetting.Builder().name("hostiles").description("They may pick hostile mobs too.").defaultValue(false).build());
   private final Setting<Boolean> invisible = this.sgTargets
      .add(new BoolSetting.Builder().name("invisible").description("They may pick invisible targets.").defaultValue(false).build());
   private final Setting<Boolean> armourless = this.sgTargets
      .add(new BoolSetting.Builder().name("armourless").description("They may pick players wearing no armour at all. Off: only armoured players.").defaultValue(true).build());
   private final Setting<Priority> priority = this.sgTargets
      .add(
         new EnumSetting.Builder<Priority>()
            .name("priority")
            .description("Which target wins when several are in reach. Closest to crosshair keeps your aim moving the least.")
            .defaultValue(Priority.Crosshair)
            .build()
      );
   private final Setting<Boolean> switchBack = this.sgHotbar
      .add(
         new BoolSetting.Builder()
            .name("switch-back")
            .description("After a swap (crystal, anchor, mace, axe, spear, pearl) go back to the slot you were on, unless you scrolled away yourself.")
            .defaultValue(true)
            .build()
      );
   private final Setting<Boolean> debug = this.sgDebug
      .add(new BoolSetting.Builder().name("debug").description("Every combat module says in chat (only you see it) what it does and why it holds back.").defaultValue(false).build());

   public CombatSettings() {
      super(SpecterClientAddon.PVP, "combat", "The shared Combat page: targets, priority, hotbar return and debug for all PvP modules. Switching it on or off does nothing.");
      instance = this;
      com.jfant.specter.pvp.CombatState.ensure();
   }

   private static CombatSettings get() {
      return instance != null ? instance : Modules.get().get(CombatSettings.class);
   }

   public static boolean players() {
      CombatSettings s = get();
      return s == null || s.players.get();
   }

   public static boolean hostiles() {
      CombatSettings s = get();
      return s != null && s.hostiles.get();
   }

   public static boolean invisible() {
      CombatSettings s = get();
      return s != null && s.invisible.get();
   }

   public static boolean armourless() {
      CombatSettings s = get();
      return s == null || s.armourless.get();
   }

   public static Priority priority() {
      CombatSettings s = get();
      return s == null ? Priority.Crosshair : s.priority.get();
   }

   public static boolean switchBack() {
      CombatSettings s = get();
      return s == null || s.switchBack.get();
   }

   public static boolean debug() {
      CombatSettings s = get();
      return s != null && s.debug.get();
   }
}
