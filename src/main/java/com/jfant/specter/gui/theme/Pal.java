package com.jfant.specter.gui.theme;

/**
 * The live theme for drawing code. Read these at draw time and never keep a copy in a field: previews
 * ({@link #push}) and cross-fades rewrite them, and everything that reads them follows for free. Render thread only.
 */
public final class Pal {
   public static int bgTop;
   public static int bgBottom;
   public static int border;
   public static int accent;
   public static int accent2;
   public static int text;
   public static int textDim;
   public static int surface;
   public static int card;
   public static int cardHover;
   public static int wash;
   public static int cardActive;
   public static int inset;
   public static int field;
   public static int menu;
   public static int overlay;
   public static int backdrop;
   public static int tooltip;
   public static int borderInner;
   public static int smoothFrame;
   public static int edge;
   public static int divider;
   public static int sheen;
   public static int accentText;
   public static int accentSoft;
   public static int accentDeep;
   public static int glow;
   public static int textStrong;
   public static int textMuted;
   public static int title;
   public static int success;
   public static int warn;
   public static int danger;
   public static int info;
   public static int toggleOn;
   public static int toggleOff;
   public static int knob;
   public static int trackOff;
   public static int sliderTrack;
   public static int sliderTrack2;
   public static int scrollbar;
   public static int buttonTop;
   public static int buttonBottom;
   public static int buttonHover;
   public static int buttonPress;
   public static int headerTop;
   public static int headerBottom;
   public static int headerHoverTop;
   public static int headerHoverBottom;
   public static int hudBg;
   public static int hudBgBottom;
   public static int hudBorder;
   public static int hudText;
   public static int hudLabel;
   public static int hudDim;
   public static int health;
   public static int absorption;
   public static int glint;
   public static int sparkle;
   public static int plusAccent;

   public static float radius = 4, radiusSmall = 3, borderWidth = 1, glass = 1, shadow, shadowSize = 6, hudOpacity = 1;
   public static boolean pixel, glints, sparkles, headerGradient = true, blur, light, textShadow = true;
   public static Param.FontChoice font = Param.FontChoice.Smooth;
   public static Param.MotionStyle motion = Param.MotionStyle.Smooth;
   public static Param.HudStyle hudStyle = Param.HudStyle.Auto;
   public static Param.Ambience ambience = Param.Ambience.None;

   /** What is loaded right now (the live palette, or a pushed preview). */
   private static Palette current;
   private static final Palette[] stack = new Palette[4];
   private static int depth;
   /** Bumped whenever the fields change. */
   private static int revision;

   static {
      // Classic until the manager loads the saved theme, so nothing drawn early looks wrong.
      for (ThemeDef def : BuiltinThemes.create()) {
         if (def.id.equals(BuiltinThemes.CLASSIC)) {
            load(Themes.resolve(def, new Palette()));
            break;
         }
      }
   }

   private Pal() {
   }

   public static int revision() {
      return revision;
   }

   public static Palette current() {
      return current;
   }

   /** Draws with another palette until {@link #pop}. Fixed depth, no allocation. */
   public static void push(Palette p) {
      if (depth < stack.length) stack[depth] = current;
      depth++;
      load(p);
   }

   public static void pop() {
      if (depth <= 0) return;
      depth--;
      if (depth < stack.length && stack[depth] != null) load(stack[depth]);
   }

   static boolean pushed() {
      return depth > 0;
   }

   static void load(Palette p) {
      current = p;
      int[] c = p.colors;
      bgTop = c[Token.BG_TOP.ordinal()];
      bgBottom = c[Token.BG_BOTTOM.ordinal()];
      border = c[Token.BORDER.ordinal()];
      accent = c[Token.ACCENT.ordinal()];
      accent2 = c[Token.ACCENT2.ordinal()];
      text = c[Token.TEXT.ordinal()];
      textDim = c[Token.TEXT_DIM.ordinal()];
      surface = c[Token.SURFACE.ordinal()];
      card = c[Token.CARD.ordinal()];
      cardHover = c[Token.CARD_HOVER.ordinal()];
      wash = c[Token.WASH.ordinal()];
      cardActive = c[Token.CARD_ACTIVE.ordinal()];
      inset = c[Token.INSET.ordinal()];
      field = c[Token.FIELD.ordinal()];
      menu = c[Token.MENU.ordinal()];
      overlay = c[Token.OVERLAY.ordinal()];
      backdrop = c[Token.BACKDROP.ordinal()];
      tooltip = c[Token.TOOLTIP.ordinal()];
      borderInner = c[Token.BORDER_INNER.ordinal()];
      smoothFrame = c[Token.SMOOTH_FRAME.ordinal()];
      edge = c[Token.EDGE.ordinal()];
      divider = c[Token.DIVIDER.ordinal()];
      sheen = c[Token.SHEEN.ordinal()];
      accentText = c[Token.ACCENT_TEXT.ordinal()];
      accentSoft = c[Token.ACCENT_SOFT.ordinal()];
      accentDeep = c[Token.ACCENT_DEEP.ordinal()];
      glow = c[Token.GLOW.ordinal()];
      textStrong = c[Token.TEXT_STRONG.ordinal()];
      textMuted = c[Token.TEXT_MUTED.ordinal()];
      title = c[Token.TITLE.ordinal()];
      success = c[Token.SUCCESS.ordinal()];
      warn = c[Token.WARN.ordinal()];
      danger = c[Token.DANGER.ordinal()];
      info = c[Token.INFO.ordinal()];
      toggleOn = c[Token.TOGGLE_ON.ordinal()];
      toggleOff = c[Token.TOGGLE_OFF.ordinal()];
      knob = c[Token.KNOB.ordinal()];
      trackOff = c[Token.TRACK_OFF.ordinal()];
      sliderTrack = c[Token.SLIDER_TRACK.ordinal()];
      sliderTrack2 = c[Token.SLIDER_TRACK2.ordinal()];
      scrollbar = c[Token.SCROLLBAR.ordinal()];
      buttonTop = c[Token.BUTTON_TOP.ordinal()];
      buttonBottom = c[Token.BUTTON_BOTTOM.ordinal()];
      buttonHover = c[Token.BUTTON_HOVER.ordinal()];
      buttonPress = c[Token.BUTTON_PRESS.ordinal()];
      headerTop = c[Token.HEADER_TOP.ordinal()];
      headerBottom = c[Token.HEADER_BOTTOM.ordinal()];
      headerHoverTop = c[Token.HEADER_HOVER_TOP.ordinal()];
      headerHoverBottom = c[Token.HEADER_HOVER_BOTTOM.ordinal()];
      hudBg = c[Token.HUD_BG.ordinal()];
      hudBgBottom = c[Token.HUD_BG_BOTTOM.ordinal()];
      hudBorder = c[Token.HUD_BORDER.ordinal()];
      hudText = c[Token.HUD_TEXT.ordinal()];
      hudLabel = c[Token.HUD_LABEL.ordinal()];
      hudDim = c[Token.HUD_DIM.ordinal()];
      health = c[Token.HEALTH.ordinal()];
      absorption = c[Token.ABSORPTION.ordinal()];
      glint = c[Token.GLINT.ordinal()];
      sparkle = c[Token.SPARKLE.ordinal()];
      plusAccent = c[Token.PLUS_ACCENT.ordinal()];

      radius = p.param(Param.RADIUS);
      radiusSmall = p.param(Param.RADIUS_SMALL);
      borderWidth = p.param(Param.BORDER_WIDTH);
      glass = p.param(Param.GLASS);
      shadow = p.param(Param.SHADOW);
      shadowSize = p.param(Param.SHADOW_SIZE);
      hudOpacity = p.param(Param.HUD_OPACITY);
      pixel = p.<Param.Shape>choice(Param.SHAPE) == Param.Shape.Pixel;
      font = p.choice(Param.FONT);
      motion = p.choice(Param.MOTION);
      hudStyle = p.choice(Param.HUD_STYLE);
      ambience = p.choice(Param.AMBIENCE);
      glints = p.flag(Param.GLINTS);
      sparkles = p.flag(Param.SPARKLES);
      headerGradient = p.flag(Param.HEADER_GRADIENT);
      blur = p.flag(Param.BLUR);
      light = p.flag(Param.LIGHT);
      textShadow = p.flag(Param.TEXT_SHADOW);
      revision++;
      com.jfant.specter.render.PurpleCard.reload();
   }

   // ---- helpers for drawing code --------------------------------------------------------------------------------

   /** color with its alpha replaced. */
   public static int a(int color, int alpha) {
      return Palette.withAlpha(color, alpha);
   }

   /** color with its alpha scaled by k. */
   public static int fade(int color, float k) {
      return Palette.fade(color, k);
   }

   public static int mix(int from, int to, float t) {
      return Palette.mix(from, to, t);
   }
}
