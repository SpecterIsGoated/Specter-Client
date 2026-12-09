package com.jfant.specter.gui;

import com.jfant.specter.core.gui.themes.meteor.MeteorGuiTheme;
import com.jfant.specter.core.gui.widgets.WTooltip;
import com.jfant.specter.core.gui.widgets.WWidget;
import com.jfant.specter.core.gui.widgets.containers.WWindow;
import com.jfant.specter.core.gui.widgets.input.WSlider;
import com.jfant.specter.core.gui.widgets.pressable.WCheckbox;
import com.jfant.specter.core.settings.ColorSetting;
import com.jfant.specter.core.systems.modules.Module;
import com.jfant.specter.core.utils.render.color.SettingColor;
import com.jfant.specter.gui.theme.Pal;
import com.jfant.specter.gui.theme.Palette;
import com.jfant.specter.gui.theme.Themes;
import com.jfant.specter.gui.widgets.WSpecterCheckbox;
import com.jfant.specter.gui.widgets.WSpecterModule;
import com.jfant.specter.gui.widgets.WSpecterSlider;
import com.jfant.specter.gui.widgets.WSpecterTooltip;
import com.jfant.specter.gui.widgets.WSpecterWindow;
import com.jfant.specter.mixin.GuiThemeAccessor;

public class SpecterGuiTheme extends MeteorGuiTheme {
   public SpecterGuiTheme() {
      ((GuiThemeAccessor)this).specter$setName("Specter");
      Themes.onChange(this::recolor);
   }

   /** Maps the active theme onto Meteor's theme colours (and the Meteor glass). Runs on every theme change. */
   public void recolor() {
      Glass.refresh();
      int bgTop = Pal.bgTop | 0xFF000000;
      int bgBottom = Pal.bgBottom | 0xFF000000;
      int border = Pal.border | 0xFF000000;
      this.recolor("accent-color", Pal.a(Pal.accent, 255));
      this.recolor("checkbox-color", Pal.a(Pal.accent, 255));
      this.recolor("text-color", Pal.light ? Pal.text : Palette.mix(Pal.text, 0xFFFFFFFF, 0.32F));
      this.recolor("text-secondary-text-color", Pal.textDim);
      this.recolor("title-text-color", Pal.title);
      this.recolor("text-highlight-color", Pal.a(Pal.accent, 90));
      this.recolor("background-color", Pal.a(bgBottom, 200));
      this.recolor("hovered-background-color", Pal.a(bgTop, 210));
      this.recolor("pressed-background-color", Pal.a(Palette.mix(bgTop, border, 0.3F), 220));
      this.recolor("module-background-color", Pal.a(border, 70));
      this.recolor("outline-color", Pal.border);
      this.recolor("hovered-outline-color", Pal.a(Palette.mix(border, Pal.glint, 0.5F), 230));
      this.recolor("pressed-outline-color", Pal.a(Pal.glint, 240));
      this.recolor("separator-text-color", Pal.title);
      this.recolor("separator-center-color", Pal.a(Pal.glint, 255));
      this.recolor("separator-edges-color", Pal.a(border, 150));
      this.recolor("Scrollbar-color", Pal.a(Palette.mix(bgTop, border, 0.15F), 200));
      this.recolor("hovered-Scrollbar-color", Pal.a(Palette.mix(bgTop, border, 0.5F), 210));
      this.recolor("pressed-Scrollbar-color", Pal.a(Palette.mix(bgTop, border, 0.95F), 220));
      this.recolor("slider-handle-color", Pal.a(Pal.accent, 255));
      this.recolor("hovered-slider-handle-color", Pal.a(Palette.mix(Pal.accent, 0xFFFFFFFF, 0.25F), 255));
      this.recolor("pressed-slider-handle-color", Pal.a(Palette.mix(Pal.accent, 0xFFFFFFFF, 0.45F), 255));
      this.recolor("slider-left-color", Pal.a(Pal.accent2, 255));
      this.recolor("slider-right-color", Pal.a(bgBottom, 200));
   }

   private void recolor(String name, int argb) {
      this.recolor(name, argb >> 16 & 0xFF, argb >> 8 & 0xFF, argb & 0xFF, argb >>> 24);
   }

   private void recolor(String name, int r, int g, int b, int a) {
      if (this.settings.get(name) instanceof ColorSetting color) {
         SettingColor value = color.getDefaultValue();
         value.set(r, g, b, a);
         color.reset();
      }
   }

   @Override
   public WWindow window(WWidget icon, String title) {
      return this.w(new WSpecterWindow(icon, title));
   }

   @Override
   public WWidget module(Module module, String title) {
      return this.w(new WSpecterModule(module, title));
   }

   @Override
   public WCheckbox checkbox(boolean checked) {
      return this.w(new WSpecterCheckbox(checked));
   }

   @Override
   public WSlider slider(double value, double min, double max) {
      return this.w(new WSpecterSlider(value, min, max));
   }

   @Override
   public WTooltip tooltip(String text) {
      return this.w(new WSpecterTooltip(text));
   }
}
