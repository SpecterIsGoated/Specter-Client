package com.jfant.specter.gui.theme;

/**
 * A theme as authored: only the tokens and params it states. Everything else comes from its base theme (custom themes)
 * and then from the derivation rules. Built-ins have no base.
 */
public final class ThemeDef {
   public final String id;
   public String name;
   public String description;
   public final boolean builtIn;
   /** Base theme id for custom themes ("classic" if unknown), null for built-ins. */
   public String base;
   public final int[] colors = new int[Token.COUNT];
   public final boolean[] colorSet = new boolean[Token.COUNT];
   public final float[] params = new float[Param.ALL.length];
   public final boolean[] paramSet = new boolean[Param.ALL.length];

   public ThemeDef(String id, String name, String description, boolean builtIn, String base) {
      this.id = id;
      this.name = name;
      this.description = description;
      this.builtIn = builtIn;
      this.base = base;
   }

   public ThemeDef color(Token t, int argb) {
      this.colors[t.ordinal()] = argb;
      this.colorSet[t.ordinal()] = true;
      return this;
   }

   public ThemeDef clearColor(Token t) {
      this.colorSet[t.ordinal()] = false;
      return this;
   }

   public boolean has(Token t) {
      return this.colorSet[t.ordinal()];
   }

   public ThemeDef param(Param p, double value) {
      this.params[p.ordinal()] = (float)Math.clamp(value, p.kind == Param.Kind.ENUM ? 0 : p.min, p.kind == Param.Kind.ENUM ? p.choices().length - 1 : p.max);
      this.paramSet[p.ordinal()] = true;
      return this;
   }

   public ThemeDef flag(Param p, boolean on) {
      return this.param(p, on ? 1 : 0);
   }

   public ThemeDef choice(Param p, Enum<?> value) {
      return this.param(p, value.ordinal());
   }

   public ThemeDef clearParam(Param p) {
      this.paramSet[p.ordinal()] = false;
      return this;
   }

   public boolean has(Param p) {
      return this.paramSet[p.ordinal()];
   }

   /** The seven base colours, in Token order (bgTop, bgBottom, border, accent, accent2, text, textDim). */
   public ThemeDef base(int... seven) {
      for (int i = 0; i < Math.min(seven.length, Token.BASE_COUNT); i++) this.color(Token.ALL[i], seven[i]);
      return this;
   }

   public void copyFrom(ThemeDef o) {
      System.arraycopy(o.colors, 0, this.colors, 0, this.colors.length);
      System.arraycopy(o.colorSet, 0, this.colorSet, 0, this.colorSet.length);
      System.arraycopy(o.params, 0, this.params, 0, this.params.length);
      System.arraycopy(o.paramSet, 0, this.paramSet, 0, this.paramSet.length);
   }

   public boolean custom() {
      return !this.builtIn;
   }

   @Override
   public String toString() {
      return this.name;
   }
}
