package com.jfant.specter.modules;

import com.jfant.specter.SpecterClientAddon;
import com.jfant.specter.core.events.render.Render3DEvent;
import com.jfant.specter.core.events.world.TickEvent;
import com.jfant.specter.core.settings.ColorSetting;
import com.jfant.specter.core.settings.DoubleSetting;
import com.jfant.specter.core.settings.IntSetting;
import com.jfant.specter.core.settings.Setting;
import com.jfant.specter.core.settings.SettingGroup;
import com.jfant.specter.core.systems.modules.Module;
import com.jfant.specter.core.utils.render.color.Color;
import com.jfant.specter.core.utils.render.color.SettingColor;
import meteordevelopment.orbit.EventHandler;

/** An expanding ring on the ground where you jumped. Only you see it. */
public class JumpCircles extends Module {
   private static final int MAX = 12;
   private static final int SEGMENTS = 28;
   private final SettingGroup sgLook = this.settings.getDefaultGroup();
   private final Setting<SettingColor> color = this.sgLook
      .add(new ColorSetting.Builder().name("color").description("The ring colour.").defaultValue(new SettingColor(170, 110, 255, 220)).build());
   private final Setting<Double> radius = this.sgLook
      .add(new DoubleSetting.Builder().name("radius").description("How wide the ring grows, in blocks.").defaultValue(1.6).range(0.5, 5.0).sliderRange(0.5, 4.0).build());
   private final Setting<Integer> time = this.sgLook
      .add(new IntSetting.Builder().name("duration").description("How long a ring lasts, in milliseconds.").defaultValue(650).range(200, 2000).sliderRange(200, 1500).build());

   private final double[] x = new double[MAX];
   private final double[] y = new double[MAX];
   private final double[] z = new double[MAX];
   private final long[] born = new long[MAX];
   private int head;
   private int count;
   private boolean wasOnGround = true;
   private final Color line = new Color();

   public JumpCircles() {
      super(SpecterClientAddon.VISUALS, "jump-circles", "An expanding ring on the ground every time you jump. Only you see it.");
   }

   @Override
   public void onDeactivate() {
      this.count = 0;
   }

   @EventHandler
   private void onTick(TickEvent.Post event) {
      if (this.mc.player == null) return;
      boolean ground = this.mc.player.onGround();
      if (this.wasOnGround && !ground && this.mc.player.getDeltaMovement().y > 0.1 && !this.mc.player.isInWater() && !this.mc.player.isFallFlying()) {
         this.x[this.head] = this.mc.player.getX();
         this.y[this.head] = this.mc.player.getY() + 0.02;
         this.z[this.head] = this.mc.player.getZ();
         this.born[this.head] = System.currentTimeMillis();
         this.head = (this.head + 1) % MAX;
         this.count = Math.min(MAX, this.count + 1);
      }

      this.wasOnGround = ground;
   }

   @EventHandler
   private void onRender3D(Render3DEvent event) {
      if (this.count == 0) return;
      long now = System.currentTimeMillis();
      long life = this.time.get();
      SettingColor base = this.color.get();
      int alive = 0;
      for (int n = 0; n < this.count; n++) {
         int i = Math.floorMod(this.head - 1 - n, MAX);
         float p = (now - this.born[i]) / (float)life;
         if (p >= 1.0F) continue;
         alive++;
         float ease = 1.0F - (1.0F - p) * (1.0F - p);
         double r = 0.25 + this.radius.get() * ease;
         this.line.set(base.r, base.g, base.b, Math.round(base.a * (1.0F - p) * (1.0F - p)));
         double px = this.x[i] + r;
         double pz = this.z[i];
         for (int s = 1; s <= SEGMENTS; s++) {
            double a = s * Math.PI * 2.0 / SEGMENTS;
            double nx = this.x[i] + Math.cos(a) * r;
            double nz = this.z[i] + Math.sin(a) * r;
            event.renderer.line(px, this.y[i], pz, nx, this.y[i], nz, this.line);
            px = nx;
            pz = nz;
         }
      }

      if (alive == 0) this.count = 0;
   }
}
