package com.jfant.specter.render;

import com.jfant.specter.core.systems.config.Config;
import com.jfant.specter.gui.theme.Pal;

/** Config override for the shape of the GUI and HUD cards. Theme follows the active theme's shape. */
public enum ShapeStyle {
   Theme("Theme"),
   Smooth("Smooth"),
   Pixel("Pixel");

   private final String title;
   private static Config config;

   ShapeStyle(String title) {
      this.title = title;
   }

   @Override
   public String toString() {
      return this.title;
   }

   /** Smooth glass, smooth corners and the smooth font (else: pixel corners, glints, sparkles, pixel font). */
   public static boolean smooth() {
      if (config == null) {
         config = Config.get();
      }

      ShapeStyle s = config == null ? Theme : config.shapeStyle.get();
      return s == Smooth || s == Theme && !Pal.pixel;
   }
}
