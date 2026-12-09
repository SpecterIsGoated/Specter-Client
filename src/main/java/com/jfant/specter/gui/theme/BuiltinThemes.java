package com.jfant.specter.gui.theme;

import static com.jfant.specter.gui.theme.Param.*;
import static com.jfant.specter.gui.theme.Token.*;

import java.util.List;

/** The themes that ship with Specter. Values are Specter's own (gui-design.md 4.3). */
public final class BuiltinThemes {
   public static final String CLASSIC = "classic";

   private BuiltinThemes() {
   }

   public static List<ThemeDef> create() {
      return List.of(
         classic(),
         t("midnight", "Midnight", "Navy glass with a cool blue accent.", 0xD80B1222, 0xE0070B16, 0x803A5A8C, 0xFF5B8CFF, 0xFF7FD1FF, 0xFFE6ECF8, 0xFF9DAAC4)
            .param(RADIUS, 6).param(SHADOW, 0.6).flag(BLUR, true),
         t("nebula", "Nebula", "Deep violet fading into teal, with drifting stars.", 0xCC1A0F2E, 0xD80C0A1F, 0x807A4FD6, 0xFFB06CFF, 0xFF4FD8E8, 0xFFEDE6FF, 0xFFB3A6D6)
            .param(RADIUS, 7).flag(SPARKLES, true).param(SHADOW, 0.5),
         t("obsidian", "Obsidian", "Near-black glass, quiet lavender accent.", 0xF00C0A10, 0xF2070609, 0x33FFFFFF, 0xFFA78BFA, 0xFF7C5CE0, 0xFFF4F2F7, 0xFFA19DAA)
            .color(CARD, 0x0CFFFFFF).param(RADIUS, 5).param(SHADOW, 0.8),
         t("arctic", "Arctic", "A light theme: frosted white glass and ice blue.", 0xE6EEF4FA, 0xEDE3ECF5, 0x668FB3D9, 0xFF2F8FE0, 0xFF5CC8F0, 0xFF1B2A3D, 0xFF51647D)
            .flag(LIGHT, true).flag(TEXT_SHADOW, false).color(KNOB, 0xFFFFFFFF).color(INSET, 0xCCDCE6F0).color(DIVIDER, 0x26223A55)
            .color(TOGGLE_ON, 0xFF22B573).color(TOGGLE_OFF, 0xFFE0444A).param(RADIUS, 8).param(SHADOW, 0.35),
         t("crimson", "Crimson", "Dark red glass with a hot coral accent.", 0xD8230A10, 0xE0140507, 0x90B3263A, 0xFFFF4D5E, 0xFFFF8A5C, 0xFFFBE9EB, 0xFFD4A3A9)
            .param(RADIUS, 4).param(SHADOW, 0.55),
         t("emerald", "Emerald", "Forest glass, mint and lime.", 0xD80A1D17, 0xE005120D, 0x80268F6A, 0xFF34E0A1, 0xFFB8F25C, 0xFFE8FBF2, 0xFF9FCBB8)
            .param(RADIUS, 6),
         t("violet", "Violet", "Royal purple with a magenta edge.", 0xD8190F33, 0xE00F0822, 0x808C5CF0, 0xFF9D7BFF, 0xFFE07BFF, 0xFFF1ECFF, 0xFFB9AEDB)
            .param(RADIUS, 6).param(SHADOW, 0.5),
         t("minimal-dark", "Minimal Dark", "Flat charcoal, one blue accent, no frills.", 0xF2161618, 0xF2161618, 0x26FFFFFF, 0xFF6AA8FF, 0xFF6AA8FF, 0xFFEDEDEF, 0xFF9A9AA2)
            .color(SURFACE, 0xFF1E1E21).color(INSET, 0xFF101012).flag(HEADER_GRADIENT, false).param(RADIUS, 3).param(RADIUS_SMALL, 2).param(SHADOW, 0.3),
         t("cyberpunk", "Cyberpunk", "Black, neon yellow and hot pink. Sharp corners.", 0xE00A0A12, 0xE8050508, 0xCCF5E50A, 0xFFF5E50A, 0xFFFF2BD6, 0xFFF2F2F2, 0xFF9FE8FF)
            .color(ACCENT_TEXT, 0xFF0A0A0A).color(TEXT_MUTED, 0xFF6B7A8C).param(RADIUS, 0).param(RADIUS_SMALL, 0).param(SHADOW, 0.7)
            .choice(MOTION, MotionStyle.Snappy),
         t("monochrome", "Monochrome", "Pure greys. Colour only where it means something.", 0xE0141414, 0xE80C0C0C, 0x59FFFFFF, 0xFFFFFFFF, 0xFFBDBDBD, 0xFFFFFFFF, 0xFFA8A8A8)
            .color(ACCENT_TEXT, 0xFF000000).flag(HEADER_GRADIENT, false).param(RADIUS, 4),
         t("sakura", "Sakura", "Cherry blossom pink and peach.", 0xD82A1520, 0xE01A0C14, 0x80D97AA6, 0xFFFF9EC4, 0xFFFFD3A8, 0xFFFFF0F5, 0xFFD9B3C2)
            .param(RADIUS, 8).flag(SPARKLES, true),
         t("sunset", "Sunset", "Ember orange melting into rose.", 0xD82A1410, 0xE0180A10, 0x80D9683A, 0xFFFF8A3D, 0xFFFF4F8B, 0xFFFFF1E8, 0xFFD9B5A3)
            .param(RADIUS, 6),
         t("ocean", "Ocean", "Deep sea teal and bright water blue.", 0xD8061A24, 0xE0030E16, 0x80207A8C, 0xFF22D3C5, 0xFF3B9DFF, 0xFFE6FAFB, 0xFF96C3C9)
            .param(RADIUS, 7).flag(BLUR, true),
         t("donut", "Donut", "Chocolate glaze, strawberry frosting, sprinkles.", 0xD82B1A12, 0xE01A0F0A, 0x80B5704A, 0xFFFF8FB8, 0xFFFFD27F, 0xFFFFF4EA, 0xFFD9BFA8)
            .param(RADIUS, 8).flag(SPARKLES, true),
         t("christmas", "Christmas", "Pine green, berry red and gold, with snow in the world.", 0xD80B1E14, 0xE0061009, 0x80B83A3A, 0xFFE63946, 0xFFFFD166, 0xFFF5FFF7, 0xFFB5D6BE)
            .flag(SPARKLES, true).choice(AMBIENCE, Ambience.Christmas)
      );
   }

   /** Specter Classic: today's look, exactly. Every value below is the literal the GUI used before themes existed. */
   private static ThemeDef classic() {
      return t(CLASSIC, "Specter Classic", "Purple glass and pink: the original Specter look.", 0xAA3C1B6C, 0xB827104C, 0xD87F3FB2, 0xFFFF6EC7, 0xFFC860E0, 0xFFE2D4F7, 0xFFC0ADDD)
         .color(BORDER_INNER, 0x50C79BF5)
         .color(SMOOTH_FRAME, 0xB89A5BD0)
         .color(EDGE, 0xB07F3FB2)
         .color(TITLE, 0xFFEFBDFF)
         .color(TEXT_STRONG, 0xFFFFFFFF)
         .color(INSET, 0x80170926)
         .color(FIELD, 0xA00D0518)
         .color(MENU, 0x38000000)
         .color(CARD_HOVER, 0x22FFFFFF)
         .color(WASH, 0x24FFFFFF)
         .color(DIVIDER, 0x55E2CCFF)
         .color(SHEEN, 0x16FFFFFF)
         .color(ACCENT_DEEP, 0xFFC84FA0)
         .color(KNOB, 0xFFF4E8FF)
         .color(TRACK_OFF, 0xFF2A1646)
         .color(SLIDER_TRACK, 0xFF140A24)
         .color(SLIDER_TRACK2, 0xFF1E1036)
         .color(SCROLLBAR, 0xA0E2CCFF)
         .color(BUTTON_TOP, 0x60702FA0)
         .color(BUTTON_BOTTOM, 0x40401870)
         .color(BUTTON_HOVER, 0x80B040E0)
         .color(BUTTON_PRESS, 0xA0D060FF)
         .color(HEADER_TOP, 0x48B040E0)
         .color(HEADER_BOTTOM, 0x28702FA0)
         .color(HEADER_HOVER_TOP, 0x70C060F0)
         .color(HEADER_HOVER_BOTTOM, 0x50803AC0)
         .color(SUCCESS, 0xFF3DD68C)
         .color(DANGER, 0xFFE5484D)
         .color(INFO, 0xFFB58CFF)
         .color(GLINT, 0xFFC9A2F7)
         .color(SPARKLE, 0xFFF6EBFF)
         .param(RADIUS, 4)
         .param(RADIUS_SMALL, 3)
         .param(SHADOW, 0); // glints and sparkles: the Pixel shape always has them; in Smooth Classic has none (as before)
   }

   private static ThemeDef t(String id, String name, String about, int... seven) {
      return new ThemeDef(id, name, about, true, null).base(seven);
   }
}
