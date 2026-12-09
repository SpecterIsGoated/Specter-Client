package com.jfant.specter.modules;

import com.jfant.specter.SpecterClientAddon;
import com.jfant.specter.core.events.render.Render3DEvent;
import com.jfant.specter.core.settings.BoolSetting;
import com.jfant.specter.core.settings.ColorSetting;
import com.jfant.specter.core.settings.DoubleSetting;
import com.jfant.specter.core.settings.IntSetting;
import com.jfant.specter.core.settings.Setting;
import com.jfant.specter.core.settings.SettingGroup;
import com.jfant.specter.core.systems.modules.Module;
import com.jfant.specter.core.utils.render.color.Color;
import com.jfant.specter.core.utils.render.color.SettingColor;
import meteordevelopment.orbit.EventHandler;

/** A ribbon that follows you and fades out behind. Only you see it. */
public class Trail extends Module {
   private static final int CAP = 120;
   private final SettingGroup sgLook = this.settings.getDefaultGroup();
   private final Setting<SettingColor> color = this.sgLook
      .add(new ColorSetting.Builder().name("color").description("The ribbon colour.").defaultValue(new SettingColor(120, 200, 255, 200)).build());
   private final Setting<Integer> time = this.sgLook
      .add(new IntSetting.Builder().name("duration").description("How long the ribbon lasts, in milliseconds.").defaultValue(1400).range(300, 4000).sliderRange(300, 3000).build());
   private final Setting<Double> height = this.sgLook
      .add(new DoubleSetting.Builder().name("height").description("How tall the ribbon is, in blocks.").defaultValue(0.5).range(0.1, 2.0).sliderRange(0.1, 1.5).build());
   private final Setting<Boolean> onlyMoving = this.sgLook
      .add(new BoolSetting.Builder().name("only-when-moving").description("Do not add to the ribbon while you stand still.").defaultValue(true).build());

   private final double[] x = new double[CAP];
   private final double[] y = new double[CAP];
   private final double[] z = new double[CAP];
   private final long[] at = new long[CAP];
   private int head;
   private int count;
   private long lastSample;
   private final Color a = new Color();
   private final Color b = new Color();

   public Trail() {
      super(SpecterClientAddon.VISUALS, "trail", "A ribbon that follows you and fades out behind. Only you see it.");
   }

   @Override
   public void onDeactivate() {
      this.count = 0;
   }

   @EventHandler
   private void onRender3D(Render3DEvent event) {
      if (this.mc.player == null) return;
      long now = System.currentTimeMillis();
      double px = this.mc.player.xo + (this.mc.player.getX() - this.mc.player.xo) * event.tickDelta;
      double py = this.mc.player.yo + (this.mc.player.getY() - this.mc.player.yo) * event.tickDelta;
      double pz = this.mc.player.zo + (this.mc.player.getZ() - this.mc.player.zo) * event.tickDelta;
      if (now - this.lastSample >= 30L) {
         this.lastSample = now;
         int last = Math.floorMod(this.head - 1, CAP);
         boolean moved = this.count == 0 || Math.abs(this.x[last] - px) + Math.abs(this.y[last] - py) + Math.abs(this.z[last] - pz) > 0.05;
         boolean far = this.count > 0 && Math.abs(this.x[last] - px) + Math.abs(this.z[last] - pz) > 6.0; // teleport: start a new ribbon
         if (far) this.count = 0;
         if (moved || !this.onlyMoving.get()) {
            this.x[this.head] = px;
            this.y[this.head] = py;
            this.z[this.head] = pz;
            this.at[this.head] = now;
            this.head = (this.head + 1) % CAP;
            this.count = Math.min(CAP, this.count + 1);
         }
      }

      long life = this.time.get();
      SettingColor base = this.color.get();
      double h = this.height.get();
      for (int n = 0; n + 1 < this.count; n++) {
         int i = Math.floorMod(this.head - 1 - n, CAP);
         int j = Math.floorMod(this.head - 2 - n, CAP);
         float pi = (now - this.at[i]) / (float)life;
         float pj = (now - this.at[j]) / (float)life;
         if (pj >= 1.0F) break;
         this.a.set(base.r, base.g, base.b, Math.round(base.a * Math.max(0.0F, 1.0F - pi)));
         this.b.set(base.r, base.g, base.b, Math.round(base.a * Math.max(0.0F, 1.0F - pj)));
         event.renderer.quad(this.x[i], this.y[i] + 0.05, this.z[i], this.x[i], this.y[i] + 0.05 + h, this.z[i], this.x[j], this.y[j] + 0.05 + h, this.z[j], this.x[j], this.y[j] + 0.05, this.z[j], this.a, this.a, this.b, this.b);
      }
   }
}
