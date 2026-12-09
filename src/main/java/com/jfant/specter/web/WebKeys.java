package com.jfant.specter.web;

import com.mojang.blaze3d.platform.InputConstants;
import java.awt.Component;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;

/**
 * Turns Minecraft key presses into the AWT key events JCEF takes. On Windows jcef.dll ignores the AWT key code: it reads
 * a long field named {@code scancode} from the event (a PC "set 1" scan code) and asks Windows which virtual key that is
 * on the player's keyboard layout. Minecraft 26.3 gives us SDL scancodes (physical key positions), so this maps one
 * physical-key numbering to the other.
 */
final class WebKeys {
   private static final long[] SET1 = new long[256];

   static {
      // letters, by physical position (SDL_SCANCODE_A = 4 ... Z = 29)
      long[] letters = {
         0x1E, 0x30, 0x2E, 0x20, 0x12, 0x21, 0x22, 0x23, 0x17, 0x24, 0x25, 0x26, 0x32,
         0x31, 0x18, 0x19, 0x10, 0x13, 0x1F, 0x14, 0x16, 0x2F, 0x11, 0x2D, 0x15, 0x2C
      };
      for (int i = 0; i < 26; i++) SET1[InputConstants.KEY_A + i] = letters[i];
      // 1..9 then 0 (SDL 30..39)
      for (int i = 0; i < 10; i++) SET1[InputConstants.KEY_1 + i] = 0x02 + i;
      put(InputConstants.KEY_RETURN, 0x1C);
      put(InputConstants.KEY_NUMPADENTER, 0x1C);
      put(InputConstants.KEY_ESCAPE, 0x01);
      put(InputConstants.KEY_BACKSPACE, 0x0E);
      put(InputConstants.KEY_TAB, 0x0F);
      put(InputConstants.KEY_SPACE, 0x39);
      put(InputConstants.KEY_MINUS, 0x0C);
      put(InputConstants.KEY_EQUALS, 0x0D);
      put(InputConstants.KEY_LBRACKET, 0x1A);
      put(InputConstants.KEY_RBRACKET, 0x1B);
      put(InputConstants.KEY_BACKSLASH, 0x2B);
      put(InputConstants.KEY_SEMICOLON, 0x27);
      put(InputConstants.KEY_APOSTROPHE, 0x28);
      put(InputConstants.KEY_GRAVE, 0x29);
      put(InputConstants.KEY_COMMA, 0x33);
      put(InputConstants.KEY_PERIOD, 0x34);
      put(InputConstants.KEY_SLASH, 0x35);
      // F1..F10, F11, F12
      for (int i = 0; i < 10; i++) SET1[InputConstants.KEY_F1 + i] = 0x3B + i;
      put(InputConstants.KEY_F11, 0x57);
      put(InputConstants.KEY_F12, 0x58);
      // navigation keys: Windows maps these scan codes to the arrow/Home/End/... virtual keys
      put(InputConstants.KEY_INSERT, 0x52);
      put(InputConstants.KEY_HOME, 0x47);
      put(InputConstants.KEY_PAGEUP, 0x49);
      put(InputConstants.KEY_DELETE, 0x53);
      put(InputConstants.KEY_END, 0x4F);
      put(InputConstants.KEY_PAGEDOWN, 0x51);
      put(InputConstants.KEY_RIGHT, 0x4D);
      put(InputConstants.KEY_LEFT, 0x4B);
      put(InputConstants.KEY_DOWN, 0x50);
      put(InputConstants.KEY_UP, 0x48);
      put(InputConstants.KEY_LCONTROL, 0x1D);
      put(InputConstants.KEY_RCONTROL, 0x1D);
      put(InputConstants.KEY_LSHIFT, 0x2A);
      put(InputConstants.KEY_RSHIFT, 0x36);
      put(InputConstants.KEY_LALT, 0x38);
      put(InputConstants.KEY_RALT, 0x38);
   }

   private WebKeys() {
   }

   private static void put(int sdl, long set1) {
      SET1[sdl] = set1;
   }

   /** The PC scan code for a Minecraft (SDL) key, or 0 when there is none. */
   static long scancode(int key) {
      return key >= 0 && key < SET1.length ? SET1[key] : 0L;
   }

   /** Minecraft modifier bits to AWT extended modifier masks. */
   static int modifiers(int mods) {
      int awt = 0;
      if ((mods & InputConstants.MOD_SHIFT) != 0) awt |= InputEvent.SHIFT_DOWN_MASK;
      if ((mods & InputConstants.MOD_CONTROL) != 0) awt |= InputEvent.CTRL_DOWN_MASK;
      if ((mods & InputConstants.MOD_ALT) != 0) awt |= InputEvent.ALT_DOWN_MASK;
      return awt;
   }

   /**
    * A key press/release that carries a PC scan code. jcef.dll looks the {@code scancode} field up on the event's own
    * class, so this field is the one it reads (KeyEvent's private field of the same name stays 0).
    */
   static final class ScanKey extends KeyEvent {
      private static final long serialVersionUID = 1L;
      @SuppressWarnings("unused")
      private final long scancode;

      ScanKey(Component source, boolean down, int modifiers, long scancode) {
         super(source, down ? KEY_PRESSED : KEY_RELEASED, System.currentTimeMillis(), modifiers, VK_UNDEFINED, CHAR_UNDEFINED);
         this.scancode = scancode;
      }
   }
}
