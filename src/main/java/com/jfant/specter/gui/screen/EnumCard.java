package com.jfant.specter.gui.screen;

import com.jfant.specter.core.settings.EnumSetting;
import com.jfant.specter.gui.theme.Pal;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Enum setting: a segmented control when the choices fit in one line, else a dropdown list. */
final class EnumCard extends Card {
   private static final int MAX_SEGMENTS = 4;
   private final EnumSetting<?> setting;
   /** The choices, read once (getEnumConstants copies the array on every call). */
   private final Object[] choices;

   EnumCard(EnumSetting<?> setting) {
      super(setting.title, setting.description);
      this.setting = setting;
      this.choices = setting.get().getDeclaringClass().getEnumConstants();
   }

   private Object[] values() {
      return this.choices;
   }

   private int widest() {
      int widest = 0;
      for (Object value : this.values()) widest = Math.max(widest, Ui.width(value.toString()));
      return widest;
   }

   /** Segmented when there are few choices and each fits. */
   private boolean segmented() {
      Object[] all = this.values();
      return all.length <= MAX_SEGMENTS && all.length >= 2 && (this.widest() + 10) * all.length <= this.w - 12;
   }

   @Override
   boolean compact() {
      return this.values().length > MAX_SEGMENTS;
   }

   @Override
   int minWidth() {
      return Ui.width(this.label) + this.widest() + 40;
   }

   @Override
   int height() {
      Object[] all = this.values();
      // segmented: label above the control
      return all.length <= MAX_SEGMENTS && all.length >= 2 ? 32 : 20;
   }

   @Override
   void content(GuiGraphicsExtractor ctx, int mx, int my, boolean hover) {
      Object[] all = this.values();
      if (this.h >= 32 && this.segmented()) {
         Ui.text(ctx, Ui.fit(this.label, this.w - 12), this.x + 6, this.y + 4, Pal.text);
         Ui.segmented(ctx, this, all, this.setting.get().ordinal(), this.x + 5, this.y + 15, this.w - 10, 13, mx, my);
      } else {
         int pillW = Math.min(this.w / 2, this.widest() + 24);
         int px = this.x + this.w - 5 - pillW;
         int top = this.h >= 32 ? this.y + 15 : this.y + 3;
         if (this.h >= 32) {
            Ui.text(ctx, Ui.fit(this.label, this.w - 12), this.x + 6, this.y + 4, Pal.text);
            px = this.x + 5;
            pillW = this.w - 10;
         } else {
            Ui.text(ctx, Ui.fit(this.label, px - this.x - 10), this.x + 6, Ui.textY(this.y, this.h), Pal.text);
         }

         Ui.dropdownPill(ctx, this, this.setting.get().toString(), px, top, pillW, 14, Ui.in(mx, my, px, top, pillW, 14), Popup.showing(this));
      }
   }

   @Override
   void click(int mx, int my, int button, boolean shift) {
      Object[] all = this.values();
      if (this.h >= 32 && this.segmented()) {
         if (my >= this.y + 14) {
            int i = Ui.segmentAt(all.length, this.x + 5, this.w - 10, mx);
            this.set(all[i]);
         }
         return;
      }

      if (shift) {
         this.set(all[Math.floorMod(this.setting.get().ordinal() + 1, all.length)]);
         return;
      }

      Popup.Menu menu = new Popup.Menu(this);
      for (Object value : all) {
         menu.check(value.toString(), () -> this.setting.get() == value, () -> this.set(value));
      }

      int pillW = this.h >= 32 ? this.w - 10 : Math.min(this.w / 2, this.widest() + 24);
      int px = this.h >= 32 ? this.x + 5 : this.x + this.w - 5 - pillW;
      int top = this.h >= 32 ? this.y + 15 : this.y + 3;
      menu.show(px, top, pillW, 14);
   }

   @SuppressWarnings({"unchecked", "rawtypes"})
   private void set(Object value) {
      ((EnumSetting)this.setting).set(value);
   }

   @Override
   void reset() {
      this.setting.reset();
   }
}
