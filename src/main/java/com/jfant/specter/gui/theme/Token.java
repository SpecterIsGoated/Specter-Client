package com.jfant.specter.gui.theme;

/**
 * Every colour slot of a theme. The first seven are the base tokens every theme states; the rest are derived from them
 * (see {@link Palette#derive}) unless a theme overrides them. Order is the derivation order: a rule may only read tokens
 * declared above it.
 */
public enum Token {
   // Base
   BG_TOP("bgTop", "Background top", Group.SURFACES, false),
   BG_BOTTOM("bgBottom", "Background bottom", Group.SURFACES, false),
   BORDER("border", "Border", Group.LINES, false),
   ACCENT("accent", "Accent", Group.ACCENT, false),
   ACCENT2("accent2", "Accent 2", Group.ACCENT, false),
   TEXT("text", "Text", Group.TEXT, false),
   TEXT_DIM("textDim", "Text dim", Group.TEXT, false),
   // Surfaces
   SURFACE("surface", "Surface", Group.SURFACES, false),
   CARD("card", "Card", Group.SURFACES, false),
   CARD_HOVER("cardHover", "Hover", Group.SURFACES, true),
   WASH("wash", "Row wash", Group.SURFACES, true),
   CARD_ACTIVE("cardActive", "Selected", Group.SURFACES, true),
   INSET("inset", "Inset", Group.SURFACES, false),
   FIELD("field", "Text field", Group.SURFACES, true),
   MENU("menu", "Menu", Group.SURFACES, true),
   OVERLAY("overlay", "Sheet scrim", Group.SURFACES, true),
   BACKDROP("backdrop", "World dim", Group.SURFACES, true),
   TOOLTIP("tooltip", "Tooltip", Group.SURFACES, true),
   // Lines
   BORDER_INNER("borderInner", "Inner border", Group.LINES, true),
   SMOOTH_FRAME("smoothFrame", "Glass frame", Group.LINES, true),
   EDGE("edge", "Control edge", Group.LINES, false),
   DIVIDER("divider", "Divider", Group.LINES, false),
   SHEEN("sheen", "Sheen", Group.LINES, true),
   // Accent
   ACCENT_TEXT("accentText", "Text on accent", Group.ACCENT, true),
   ACCENT_SOFT("accentSoft", "Accent soft", Group.ACCENT, true),
   ACCENT_DEEP("accentDeep", "Accent deep", Group.ACCENT, true),
   GLOW("glow", "Glow", Group.ACCENT, true),
   // Text
   TEXT_STRONG("textStrong", "Value text", Group.TEXT, false),
   TEXT_MUTED("textMuted", "Muted text", Group.TEXT, true),
   TITLE("title", "Title", Group.TEXT, false),
   // Status
   SUCCESS("success", "Success", Group.STATUS, false),
   WARN("warn", "Warning", Group.STATUS, false),
   DANGER("danger", "Danger", Group.STATUS, false),
   INFO("info", "Info", Group.STATUS, true),
   // Controls
   TOGGLE_ON("toggleOn", "Switch on (green)", Group.CONTROLS, false),
   TOGGLE_OFF("toggleOff", "Switch off (red)", Group.CONTROLS, false),
   KNOB("knob", "Knob", Group.CONTROLS, false),
   TRACK_OFF("trackOff", "Idle track", Group.CONTROLS, true),
   SLIDER_TRACK("sliderTrack", "Slider track top", Group.CONTROLS, true),
   SLIDER_TRACK2("sliderTrack2", "Slider track bottom", Group.CONTROLS, true),
   SCROLLBAR("scrollbar", "Scrollbar", Group.CONTROLS, true),
   BUTTON_TOP("buttonTop", "Button top", Group.CONTROLS, true),
   BUTTON_BOTTOM("buttonBottom", "Button bottom", Group.CONTROLS, true),
   BUTTON_HOVER("buttonHover", "Button hover", Group.CONTROLS, true),
   BUTTON_PRESS("buttonPress", "Button pressed", Group.CONTROLS, true),
   HEADER_TOP("headerTop", "Header top", Group.CONTROLS, true),
   HEADER_BOTTOM("headerBottom", "Header bottom", Group.CONTROLS, true),
   HEADER_HOVER_TOP("headerHoverTop", "Header hover top", Group.CONTROLS, true),
   HEADER_HOVER_BOTTOM("headerHoverBottom", "Header hover bottom", Group.CONTROLS, true),
   // HUD
   HUD_BG("hudBg", "HUD background top", Group.HUD, true),
   HUD_BG_BOTTOM("hudBgBottom", "HUD background bottom", Group.HUD, true),
   HUD_BORDER("hudBorder", "HUD border", Group.HUD, true),
   HUD_TEXT("hudText", "HUD text", Group.HUD, true),
   HUD_LABEL("hudLabel", "HUD label", Group.HUD, true),
   HUD_DIM("hudDim", "HUD dim", Group.HUD, true),
   HEALTH("health", "Health", Group.HUD, true),
   ABSORPTION("absorption", "Absorption", Group.HUD, true),
   // Effects
   GLINT("glint", "Glint", Group.EFFECTS, true),
   SPARKLE("sparkle", "Sparkle", Group.EFFECTS, true),
   PLUS_ACCENT("plusAccent", "Specter+ accent", Group.EFFECTS, true);

   public static final Token[] ALL = values();
   public static final int COUNT = ALL.length;
   public static final int BASE_COUNT = 7;

   public final String key;
   public final String title;
   public final Group group;
   public final boolean advanced;

   Token(String key, String title, Group group, boolean advanced) {
      this.key = key;
      this.title = title;
      this.group = group;
      this.advanced = advanced;
   }

   public boolean base() {
      return this.ordinal() < BASE_COUNT;
   }

   public static Token byKey(String key) {
      for (Token t : ALL) {
         if (t.key.equalsIgnoreCase(key)) return t;
      }
      return null;
   }

   public enum Group {
      SURFACES("Surfaces"),
      LINES("Lines"),
      ACCENT("Accent"),
      TEXT("Text"),
      STATUS("Status"),
      CONTROLS("Controls"),
      HUD("HUD"),
      EFFECTS("Effects");

      public final String title;

      Group(String title) {
         this.title = title;
      }
   }
}
