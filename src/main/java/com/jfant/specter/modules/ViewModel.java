package com.jfant.specter.modules;

import com.jfant.specter.SpecterClientAddon;
import com.jfant.specter.core.settings.DoubleSetting;
import com.jfant.specter.core.settings.Setting;
import com.jfant.specter.core.settings.SettingGroup;
import com.jfant.specter.core.systems.modules.Module;
import com.mojang.blaze3d.vertex.PoseStack;

/**
 * Moves, scales and tilts the hands and held items on your screen, and sets how fast your arm swings (this module
 * replaces Swing Speed). Only you see it.
 */
public class ViewModel extends Module {
   private static final double NORMAL_SWING = 5.0;
   private static ViewModel instance;

   private final SettingGroup sgPose = this.settings.createGroup("Position");
   private final SettingGroup sgSwing = this.settings.createGroup("Swing");
   private final Setting<Double> scale = this.sgPose
      .add(new DoubleSetting.Builder().name("scale").description("How big your hands and held items are.").defaultValue(1.0).range(0.2, 2.0).sliderRange(0.2, 2.0).build());
   private final Setting<Double> x = this.sgPose
      .add(new DoubleSetting.Builder().name("offset-x").description("Slide the hands left (negative) or right.").defaultValue(0.0).range(-1.0, 1.0).sliderRange(-1.0, 1.0).build());
   private final Setting<Double> y = this.sgPose
      .add(new DoubleSetting.Builder().name("offset-y").description("Slide the hands down (negative) or up.").defaultValue(0.0).range(-1.0, 1.0).sliderRange(-1.0, 1.0).build());
   private final Setting<Double> z = this.sgPose
      .add(new DoubleSetting.Builder().name("offset-z").description("Pull the hands toward you (positive) or push them away (negative).").defaultValue(0.0).range(-1.0, 1.0).sliderRange(-1.0, 1.0).build());
   private final Setting<Double> roll = this.sgPose
      .add(new DoubleSetting.Builder().name("tilt").description("Tilt the hands, in degrees.").defaultValue(0.0).range(-90.0, 90.0).sliderRange(-90.0, 90.0).build());
   private final Setting<Double> swing = this.sgSwing
      .add(
         new DoubleSetting.Builder()
            .name("swing-speed")
            .description("How fast your arm swings: 5 is normal, 10 is twice as fast, 1 is a fifth of the speed.")
            .defaultValue(NORMAL_SWING)
            .range(1.0, 10.0)
            .sliderRange(1.0, 10.0)
            .build()
      );

   // the old Swing Speed module saved this as "level"
   {
      this.settings.alias("level", "swing-speed");
   }

   public ViewModel() {
      super(SpecterClientAddon.VISUALS, "view-model", "Move, resize and tilt your hands and held items, and speed up or slow down your arm swing. Only you see it.");
      instance = this;
   }

   /** Applies the position to the pose stack before the hands draw; the caller pushes and pops. */
   public static void apply(PoseStack pose) {
      ViewModel self = instance;
      if (self == null || !self.isActive()) return;
      pose.translate(self.x.get().floatValue(), self.y.get().floatValue(), self.z.get().floatValue());
      float s = self.scale.get().floatValue();
      pose.scale(s, s, s);
      float r = self.roll.get().floatValue();
      if (r != 0.0F) pose.mulPose(new org.joml.Matrix4f().rotateZ((float)Math.toRadians(r)));
   }

   public static boolean active() {
      return instance != null && instance.isActive();
   }

   public static int swingTicks(int vanillaTicks) {
      ViewModel self = instance;
      if (self != null && self.isActive()) {
         double speed = self.swing.get() / NORMAL_SWING;
         return (int)Math.max(1L, Math.round(vanillaTicks / speed));
      }
      return vanillaTicks;
   }
}
