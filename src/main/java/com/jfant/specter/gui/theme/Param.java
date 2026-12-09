package com.jfant.specter.gui.theme;

/** Non-colour theme settings: shape, effects and behaviour. */
public enum Param {
   RADIUS("radius", "Corner radius", Kind.FLOAT, 0, 12, 5),
   RADIUS_SMALL("radiusSmall", "Small radius", Kind.FLOAT, 0, 8, 3),
   BORDER_WIDTH("borderWidth", "Border width", Kind.FLOAT, 0, 2, 1),
   GLASS("glass", "Glass", Kind.FLOAT, 0.4, 1.15, 1),
   SHADOW("shadow", "Shadow", Kind.FLOAT, 0, 1, 0.5),
   SHADOW_SIZE("shadowSize", "Shadow size", Kind.FLOAT, 2, 12, 6),
   HUD_OPACITY("hudOpacity", "HUD card opacity", Kind.FLOAT, 0.2, 1, 1),
   SHAPE("shape", "Shape", Kind.ENUM, 0, 0, 0),
   FONT("font", "Font", Kind.ENUM, 0, 0, 0),
   MOTION("motion", "Motion", Kind.ENUM, 0, 0, 0),
   HUD_STYLE("hudStyle", "HUD style", Kind.ENUM, 0, 0, 0),
   AMBIENCE("ambience", "World look", Kind.ENUM, 0, 0, 0),
   GLINTS("glints", "Glints", Kind.BOOL, 0, 1, 0),
   SPARKLES("sparkles", "Sparkles", Kind.BOOL, 0, 1, 0),
   HEADER_GRADIENT("headerGradient", "Header gradient", Kind.BOOL, 0, 1, 1),
   BLUR("blur", "Background blur", Kind.BOOL, 0, 1, 0),
   LIGHT("light", "Light theme", Kind.BOOL, 0, 1, 0),
   TEXT_SHADOW("textShadow", "Text shadow", Kind.BOOL, 0, 1, 1);

   public static final Param[] ALL = values();

   public final String key;
   public final String title;
   public final Kind kind;
   public final double min;
   public final double max;
   public final double def;

   Param(String key, String title, Kind kind, double min, double max, double def) {
      this.key = key;
      this.title = title;
      this.kind = kind;
      this.min = min;
      this.max = max;
      this.def = def;
   }

   public static Param byKey(String key) {
      for (Param p : ALL) {
         if (p.key.equalsIgnoreCase(key)) return p;
      }
      return null;
   }

   /** The enum constants for an ENUM param. */
   public Enum<?>[] choices() {
      return switch (this) {
         case SHAPE -> Shape.values();
         case FONT -> FontChoice.values();
         case MOTION -> MotionStyle.values();
         case HUD_STYLE -> HudStyle.values();
         case AMBIENCE -> Ambience.values();
         default -> new Enum<?>[0];
      };
   }

   public enum Kind {
      FLOAT,
      BOOL,
      ENUM
   }

   public enum Shape {
      Smooth,
      Pixel
   }

   public enum FontChoice {
      Smooth,
      Pixel,
      Minecraft
   }

   public enum MotionStyle {
      Smooth(1.0),
      Snappy(0.7),
      Bouncy(1.0),
      Calm(1.35);

      public final double multiplier;

      MotionStyle(double multiplier) {
         this.multiplier = multiplier;
      }
   }

   public enum HudStyle {
      Auto,
      Glass,
      Rounded,
      Minimal,
      Compact,
      Borderless,
      Accent,
      Outline
   }

   public enum Ambience {
      None("None", "The world as it is."),
      Christmas("Christmas", "Snow in the world and across the screen, a cold clear grade, and the click GUI in its Christmas dress."),
      Tropical("Tropical Night", "Glowing water, a light sea haze and a lush green grade."),
      Coastal("Coastal Morning", "A marine layer over the water and the washed colours of old film."),
      Cinematic("Cinematic", "A film grade - teal shadows, warm highlights, a vignette - and a light haze for depth.");

      public final String title;
      public final String about;

      Ambience(String title, String about) {
         this.title = title;
         this.about = about;
      }

      @Override
      public String toString() {
         return this.title;
      }
   }
}
