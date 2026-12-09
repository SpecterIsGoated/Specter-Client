package com.jfant.specter.modules;

import com.jfant.specter.SpecterClientAddon;
import com.jfant.specter.core.events.game.GameLeftEvent;
import com.jfant.specter.core.events.render.Render3DEvent;
import com.jfant.specter.core.events.world.TickEvent;
import com.jfant.specter.core.renderer.ShapeMode;
import com.jfant.specter.core.settings.BoolSetting;
import com.jfant.specter.core.settings.EnumSetting;
import com.jfant.specter.core.settings.DoubleSetting;
import com.jfant.specter.core.settings.IntSetting;
import com.jfant.specter.core.settings.Setting;
import com.jfant.specter.core.settings.SettingGroup;
import com.jfant.specter.core.systems.modules.Module;
import com.jfant.specter.core.systems.modules.Modules;
import com.jfant.specter.core.utils.render.color.SettingColor;
import com.jfant.specter.pvp.AimArbiter;
import com.jfant.specter.pvp.Blast;
import com.jfant.specter.pvp.Safety;
import com.jfant.specter.pvp.Hands;
import com.jfant.specter.pvp.HoldKey;
import com.jfant.specter.pvp.Pace;
import com.jfant.specter.pvp.Placing;
import com.jfant.specter.pvp.ActionClaim;
import com.jfant.specter.pvp.SlotReturn;
import com.jfant.specter.pvp.Targets;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.world.phys.Vec3;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RespawnAnchorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult.Type;
import org.jetbrains.annotations.Nullable;

public class AnchorPvp extends Module {
   private static final double TARGET_RANGE = 10.0;
   private final SettingGroup sgGeneral = this.settings.getDefaultGroup();
   private final SettingGroup sgSafety = this.settings.createGroup("Safety");
   private final SettingGroup sgRender = this.settings.createGroup("Render");
   private final SettingGroup sgAdvanced = this.settings.createGroup("Advanced", false);
   private final HoldKey hold = new HoldKey(this.sgGeneral, "it places, charges and sets off anchors");
   private final Setting<Integer> delay = this.sgGeneral
      .add(
         new IntSetting.Builder()
            .name("delay")
            .description("Ticks to wait after the last click before the next step: placing, charging with glowstone, setting off.")
            .defaultValue(1)
            .range(0, 10)
            .sliderRange(0, 10)
            .build()
      );
   private final Setting<Integer> spread = this.sgGeneral
      .add(
         new IntSetting.Builder()
            .name("random-spread")
            .description("Up to this many extra ticks on each delay, drawn fresh every click. 0 = exact.")
            .defaultValue(1)
            .range(0, 4)
            .sliderRange(0, 4)
            .build()
      );
   private final Setting<Boolean> place = this.sgGeneral
      .add(
         new BoolSetting.Builder()
            .name("place")
            .description("Put an anchor against the block you look at. Off: only charge and set off anchors already there.")
            .defaultValue(true)
            .build()
      );
   private final Setting<Double> maxSelfDamage = this.sgSafety
      .add(
         new DoubleSetting.Builder()
            .name("max-self-damage")
            .description("Never charge or set off an anchor whose blast would do you more than this (2 = one heart).")
            .defaultValue(20.0)
            .range(0.0, 36.0)
            .sliderRange(0.0, 20.0)
            .build()
      );
   private final Setting<Safety> safety = this.sgSafety
      .add(
         new EnumSetting.Builder<Safety>()
            .name("self-damage-safety")
            .description("Off: only the cap above. Anti-suicide: also never set off a blast that, with a margin, would kill you or pop a totem. Strict: a bigger margin.")
            .defaultValue(Safety.AntiSuicide)
            .build()
      );
   private final Setting<Double> minTargetDamage = this.sgAdvanced
      .add(
         new DoubleSetting.Builder()
            .name("min-target-damage")
            .description(
               "Do not put down or charge an anchor whose blast would do the player nearest it less than this (2 = one heart): it is shielded or out of reach, so the glowstone would be wasted. Ignored when nobody is near. 0 = off."
            )
            .defaultValue(2.0)
            .range(0.0, 20.0)
            .sliderRange(0.0, 10.0)
            .build()
      );
   private final Setting<Boolean> render = this.sgRender
      .add(
         new BoolSetting.Builder()
            .name("render")
            .description("Outline the anchor (or where it would go), green when its blast is safe for you, red when not.")
            .defaultValue(true)
            .build()
      );
   private static final SettingColor SAFE = new SettingColor(110, 220, 140, 45);
   private static final SettingColor UNSAFE = new SettingColor(255, 80, 80, 45);
   private static CrystalPvp.Preview preview;
   private final SlotReturn slots = new SlotReturn();
   private boolean engaged;
   private int sinceAction = 1000;
   private int idleTicks;
   private int extra;
   private BlockPos pending;
   private AnchorPvp.Step pendingStep;
   private int pendingAge = 1000;
   private String lastReason;
   @Nullable
   private AABB spot;
   private boolean spotSafe;

   // Delays merged into one; switch-back, debug and the colours moved or went; anti-suicide became the safety mode
   {
      this.settings.merge("delay", "place-delay", "charge-delay", "explode-delay");
      this.settings.removed("switch-back", "debug", "safe-color", "unsafe-color");
      this.settings.legacy("anti-suicide", tag -> this.safety.set(tag.getBooleanOr("value", true) ? Safety.AntiSuicide : Safety.Off));
   }

   public AnchorPvp() {
      super(
         SpecterClientAddon.PVP,
         "anchor-pvp",
         "Hold right-click and aim: places a respawn anchor, charges it with glowstone and sets it off, once the blast is safe for you. Does nothing in the nether."
      );
   }

   @Override
   public void onActivate() {
      this.resetState();
   }

   @Override
   public void onDeactivate() {
      this.endHold();
      if (this.mc.player != null) {
         this.slots.restore(CombatSettings.switchBack());
      }

      this.resetState();
   }

   @Nullable
   public static CrystalPvp.Preview preview() {
      AnchorPvp module = Modules.get().get(AnchorPvp.class);
      return module != null && module.isActive() ? preview : null;
   }

   @EventHandler
   private void onGameLeft(GameLeftEvent event) {
      this.resetState();
      ActionClaim.reset();
      Targets.reset();
   }

   @EventHandler
   private void onTick(TickEvent.Pre event) {
      this.sinceAction = Math.min(this.sinceAction + 1, 1000);
      this.pendingAge = Math.min(this.pendingAge + 1, 1000);
      LocalPlayer player = this.mc.player;
      if (player != null && this.mc.level != null && this.mc.gameMode != null && player.isAlive()) {
         // the blast preview is only needed while the button is held, or now and then for the Inventory Counter card
         boolean wantPlan = this.hold.held() || (Modules.get().isActive(InventoryCounter.class) && ++this.idleTicks >= 8);
         if (wantPlan) this.idleTicks = 0;
         AnchorPvp.Plan plan = wantPlan ? this.plan(player) : null;
         if (!this.hold.held() || !Hands.canAct()) {
            this.endHold();
            if (this.mc.gui.screen() == null && !ActionClaim.actedThisTick() && !ActionClaim.heldByOther(this) && this.slots.active()) {
               this.slots.restore(CombatSettings.switchBack());
            }
         } else if (ActionClaim.heldByOther(this)) {
            if (this.engaged) {
               this.hold.suppress();
            }
         } else if (this.engaged
            || this.slots.holding()
            || plan != null && (!this.hold.onUseButton() || Hands.startsFrom(player.getMainHandItem(), Items.RESPAWN_ANCHOR, Items.GLOWSTONE))) {
            this.engaged = true;
            AimArbiter.engage(AimArbiter.Priority.HOLD_ANCHOR);
            ActionClaim.acquire(this, ActionClaim.Priority.MACRO);
            this.hold.suppress();
            if (plan != null && !ActionClaim.actedThisTick()) {
               if (this.sinceAction > this.delay.get() + this.extra) {
                  if (plan.route() != -2) {
                     this.slots.take(plan.route());
                  } else if (Hands.useOn(InteractionHand.MAIN_HAND, plan.hit())) {
                     this.pending = plan.pos();
                     this.pendingStep = plan.step();
                     this.pendingAge = 0;
                     this.sinceAction = 0;
                     this.extra = Pace.ticks(0, this.spread.get());
                     this.lastReason = null;
                     if (CombatSettings.debug()) {
                        this.info("%s (+%d random ticks before the next).", new Object[]{switch (plan.step()) {
                           case PLACE -> "Placed an anchor";
                           case CHARGE -> "Charged the anchor";
                           case EXPLODE -> "Set the anchor off";
                        }, this.extra});
                     }
                  }
               }
            }
         }
      } else {
         this.endHold();
         this.slots.forget();
         preview = null;
         this.spot = null;
      }
   }

   @EventHandler
   private void onRender3D(Render3DEvent event) {
      if (this.render.get() && this.spot != null) {
         SettingColor color = this.spotSafe ? SAFE : UNSAFE;
         event.renderer.box(this.spot, color, color, ShapeMode.Both, 0);
      }
   }

   @Nullable
   private AnchorPvp.Plan plan(LocalPlayer player) {
      preview = null;
      this.spot = null;
      if (!Blast.anchorsExplode(this.mc.level)) {
         return null;
      } else if (Hands.crosshair() instanceof BlockHitResult hit && hit.getType() == Type.BLOCK) {
         BlockPos pos = hit.getBlockPos();
         if (!this.mc.level.getWorldBorder().isWithinBounds(pos)) {
            return null;
         } else {
            BlockState state = this.mc.level.getBlockState(pos);
            int window = Hands.confirmTicks();
            if (state.is(Blocks.RESPAWN_ANCHOR)) {
               boolean safe = this.previewAt(player, pos);
               this.spot = new AABB(pos);
               this.spotSafe = safe;
               int charges = state.getValue(RespawnAnchorBlock.CHARGE);
               if (charges == 0) {
                  if (pos.equals(this.pending) && this.pendingStep == AnchorPvp.Step.CHARGE && this.pendingAge < window) {
                     return this.skip("waiting for the server to charge it");
                  } else if (!safe) {
                     return this.skip("its blast would hurt you too much - not charging it");
                  } else if (this.hardlyHurts()) {
                     return this.skip("its blast would hardly hurt the target - not charging it");
                  } else {
                     int route = glowstoneRoute(player);
                     return route == -1 ? this.skip("no glowstone in the hotbar") : new AnchorPvp.Plan(AnchorPvp.Step.CHARGE, hit, pos, route);
                  }
               } else if (pos.equals(this.pending) && this.pendingStep == AnchorPvp.Step.EXPLODE && this.pendingAge < window) {
                  return this.skip("waiting for the server to set it off");
               } else if (!safe) {
                  return this.skip("its blast would hurt you too much");
               } else if (player.getOffhandItem().is(Items.GLOWSTONE) && charges < 4) {
                  return this.skip("glowstone in your offhand would charge it instead");
               } else if (player.isShiftKeyDown()) {
                  return this.skip("you are sneaking, so the click would not reach the anchor");
               } else {
                  int route = this.detonatorRoute(player);
                  return route == -1
                     ? this.skip("no non-glowstone item in the hotbar to set it off with")
                     : new AnchorPvp.Plan(AnchorPvp.Step.EXPLODE, hit, pos, route);
               }
            } else if (!this.place.get()) {
               return null;
            } else {
               BlockPos target = Placing.target(player, hit, Blocks.RESPAWN_ANCHOR.defaultBlockState());
               if (target == null) {
                  return null;
               } else {
                  this.spot = new AABB(target);
                  this.spotSafe = this.previewAt(player, target);
                  if (target.equals(this.pending) && this.pendingStep == AnchorPvp.Step.PLACE && this.pendingAge < window) {
                     return null;
                  } else if (!this.spotSafe) {
                     return this.skip("an anchor there would hurt you too much - not placing it");
                  } else if (this.hardlyHurts()) {
                     return this.skip("an anchor there would hardly hurt the target - not placing it");
                  } else if (!player.getMainHandItem().is(Items.RESPAWN_ANCHOR)) {
                     int slot = Hands.hotbarSlot(Items.RESPAWN_ANCHOR);
                     return slot == -1 ? null : new AnchorPvp.Plan(AnchorPvp.Step.PLACE, hit, target, slot);
                  } else {
                     return new AnchorPvp.Plan(AnchorPvp.Step.PLACE, hit, target, -2);
                  }
               }
            }
         }
      } else {
         return null;
      }
   }

   private boolean previewAt(LocalPlayer player, BlockPos anchor) {
      float self = Blast.anchor(player, anchor);
      Player target = Targets.current(Vec3.atCenterOf(anchor), TARGET_RANGE);
      float toTarget = target == null ? 0.0F : Blast.anchor(target, anchor);
      boolean safe = this.safety.get().safe(self, this.maxSelfDamage.get().floatValue(), Targets.health(player));
      preview = new CrystalPvp.Preview(toTarget, self, safe, target == null ? null : target.getName().getString());
      return safe;
   }

   /** A player is near the blast and it would barely touch them (shielded, or at the edge of the blast). */
   private boolean hardlyHurts() {
      CrystalPvp.Preview shown = preview;
      return shown != null && shown.targetName() != null && this.minTargetDamage.get() > 0.0 && shown.target() < this.minTargetDamage.get();
   }

   private static int glowstoneRoute(LocalPlayer player) {
      return player.getMainHandItem().is(Items.GLOWSTONE) ? -2 : Hands.hotbarSlot(Items.GLOWSTONE);
   }

   private int detonatorRoute(LocalPlayer player) {
      if (detonates(player.getMainHandItem())) {
         return -2;
      } else {
         int saved = this.slots.saved();
         Inventory inventory = player.getInventory();
         return Inventory.isHotbarSlot(saved) && detonates(inventory.getItem(saved)) ? saved : Hands.hotbarSlot(AnchorPvp::detonates);
      }
   }

   private static boolean detonates(ItemStack stack) {
      return !stack.is(Items.GLOWSTONE);
   }

   @Nullable
   private AnchorPvp.Plan skip(String reason) {
      if (CombatSettings.debug() && !reason.equals(this.lastReason)) {
         this.info("Holding back: %s.", new Object[]{reason});
      }

      this.lastReason = reason;
      return null;
   }

   private void endHold() {
      AimArbiter.disengage(AimArbiter.Priority.HOLD_ANCHOR);
      ActionClaim.release(this);
      if (this.engaged) {
         this.engaged = false;
         this.hold.release();
      }
   }

   private void resetState() {
      this.engaged = false;
      this.slots.forget();
      this.sinceAction = 1000;
      this.extra = 0;
      this.pending = null;
      this.pendingStep = null;
      this.pendingAge = 1000;
      this.lastReason = null;
      preview = null;
      this.spot = null;
      ActionClaim.release(this);
   }

   private record Plan(AnchorPvp.Step step, BlockHitResult hit, BlockPos pos, int route) {
   }

   private static enum Step {
      PLACE,
      CHARGE,
      EXPLODE;
   }
}
