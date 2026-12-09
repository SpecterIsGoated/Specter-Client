package com.jfant.specter.render;

import com.jfant.specter.core.renderer.ShapeMode;
import com.jfant.specter.core.settings.IntSetting;
import com.jfant.specter.core.settings.Setting;
import com.jfant.specter.core.settings.SettingGroup;
import com.jfant.specter.core.utils.render.color.Color;

/**
 * One look for the box ESPs: how solid the fill and the outline are, and an optional fade with distance so the close
 * finds stand out and the far ones step back. A module adds it to its render group with {@code new EspStyle(group)} and
 * asks {@link #colours} for each box. Nothing is allocated per box; the two result colours are reused.
 */
public final class EspStyle {
   private final Setting<Integer> fill;
   private final Setting<Integer> outline;
   private final Setting<Integer> fade;
   private final Color side = new Color();
   private final Color line = new Color();

   public EspStyle(SettingGroup group) {
      this.fill = group.add(
         new IntSetting.Builder()
            .name("fill-opacity")
            .description("How solid the box fill is, as a percent of its colour's own opacity. 0 draws outlines only.")
            .defaultValue(100)
            .range(0, 100)
            .sliderRange(0, 100)
            .build()
      );
      this.outline = group.add(
         new IntSetting.Builder()
            .name("outline-opacity")
            .description("How solid the box outline is, as a percent of its colour's own opacity. 0 draws fills only.")
            .defaultValue(100)
            .range(0, 100)
            .sliderRange(0, 100)
            .build()
      );
      this.fade = group.add(
         new IntSetting.Builder()
            .name("fade-distance")
            .description("Fade boxes out with distance: full strength up to half of this many blocks, a quarter of it at this distance and beyond. 0 = no fade.")
            .defaultValue(0)
            .range(0, 512)
            .sliderRange(0, 256)
            .build()
      );
   }

   /** Sets the fill and outline colour for an object at this squared distance from you. */
   public void colours(Color sideColor, Color lineColor, double distSq) {
      float k = this.fadeFactor(distSq);
      this.side.set(sideColor.r, sideColor.g, sideColor.b, scale(sideColor.a, this.fill.get() / 100.0F * k));
      this.line.set(lineColor.r, lineColor.g, lineColor.b, scale(lineColor.a, this.outline.get() / 100.0F * k));
   }

   public Color side() {
      return this.side;
   }

   public Color line() {
      return this.line;
   }

   /** The shape mode to draw with: a fill or outline set to 0 is not drawn at all. */
   public ShapeMode mode(ShapeMode wanted) {
      if (wanted == ShapeMode.Both) {
         if (this.fill.get() == 0) return ShapeMode.Lines;
         if (this.outline.get() == 0) return ShapeMode.Sides;
      }
      return wanted;
   }

   private float fadeFactor(double distSq) {
      int f = this.fade.get();
      if (f <= 0) return 1.0F;
      double start = f * 0.5;
      double d = Math.sqrt(distSq);
      if (d <= start) return 1.0F;
      if (d >= f) return 0.25F;
      return 1.0F - 0.75F * (float)((d - start) / (f - start));
   }

   private static int scale(int alpha, float k) {
      return Math.max(0, Math.min(255, Math.round(alpha * k)));
   }
}
