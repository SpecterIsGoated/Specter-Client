package com.jfant.specter.gui.theme;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.jfant.specter.anim.Motion;
import com.jfant.specter.core.SpecterCore;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The theme manager: which theme is active, cross-fades and previews, custom themes on disk, and the System property
 * Specter+ reads to follow the theme (it has no code link to Specter).
 */
public final class Themes {
   public static final String PROPERTY = "specter.theme.v1";
   private static final double FADE_SECONDS = 0.25;
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

   private static final List<ThemeDef> builtIns = new ArrayList<>();
   private static final List<ThemeDef> customs = new ArrayList<>();
   private static final List<Runnable> listeners = new ArrayList<>();
   /** Per built-in user tweaks that do not need a custom theme (world look, HUD style, HUD opacity). */
   private static final Map<String, Map<Param, Float>> userParams = new HashMap<>();

   private static ThemeDef active;
   private static ThemeDef previewing;
   /** null = the theme's own world look; else this look whatever the theme. */
   private static Param.Ambience worldLook;
   private static boolean migratedPresets;

   private static final Palette live = new Palette();
   private static final Palette from = new Palette();
   private static final Palette target = new Palette();
   private static boolean fading;
   private static double fadeStart;
   private static double fadeSeconds;
   private static boolean publishAfterFade;
   private static int revision;
   private static boolean initialised;
   private static long saveCustomAt;
   private static ThemeDef dirtyCustom;

   private Themes() {
   }

   // ---- lifecycle ---------------------------------------------------------------------------------------------

   /** Loads built-ins, custom themes and the saved state, then applies the active theme with no fade. */
   public static void init() {
      if (initialised) return;
      initialised = true;
      builtIns.clear();
      builtIns.addAll(BuiltinThemes.create());
      loadCustoms();
      String activeId = loadState();
      active = byId(activeId);
      if (active == null) active = byId(BuiltinThemes.CLASSIC);
      resolve(active, target);
      live.copy(target);
      Pal.load(live);
      Motion.style(Pal.motion.multiplier);
      notifyListeners();
      publish();
   }

   /** After modules and config are loaded: world look (and the one-time move from the old world-look module). */
   public static void afterLoad() {
      ThemeAmbience.set(effectiveAmbience());
   }

   /** Once per rendered frame: advances a cross-fade, saves edited custom themes after a second of quiet. */
   public static void frame() {
      if (!initialised) return;
      if (fading) {
         double t = fadeSeconds <= 0 ? 1 : (Motion.now() - fadeStart) / fadeSeconds;
         float k = (float)Math.clamp(t, 0.0, 1.0);
         k = k * k * (3 - 2 * k);
         live.lerp(from, target, k);
         if (!Pal.pushed()) Pal.load(live);
         revision++;
         if (t >= 1) {
            fading = false;
            live.copy(target);
            if (!Pal.pushed()) Pal.load(live);
            Motion.style(Pal.motion.multiplier);
            notifyListeners();
            if (publishAfterFade) publish();
         }
      }
      if (dirtyCustom != null && System.currentTimeMillis() >= saveCustomAt) {
         saveCustom(dirtyCustom);
         dirtyCustom = null;
      }
   }

   // ---- queries -----------------------------------------------------------------------------------------------

   public static ThemeDef active() {
      return active;
   }

   /** The theme being shown: the hover preview if any, else the active one. */
   public static ThemeDef shown() {
      return previewing != null ? previewing : active;
   }

   private static List<ThemeDef> allCache = List.of();
   private static boolean allDirty = true;

   /** Built-ins then custom themes. Read-only and cached (the Themes grid asks every frame). */
   public static List<ThemeDef> all() {
      if (allDirty || allCache.size() != builtIns.size() + customs.size()) {
         List<ThemeDef> out = new ArrayList<>(builtIns);
         out.addAll(customs);
         allCache = List.copyOf(out);
         allDirty = false;
      }

      return allCache;
   }

   public static List<ThemeDef> builtIns() {
      return builtIns;
   }

   public static List<ThemeDef> customs() {
      return customs;
   }

   public static ThemeDef byId(String id) {
      if (id == null) return null;
      for (ThemeDef d : builtIns) if (d.id.equals(id)) return d;
      for (ThemeDef d : customs) if (d.id.equals(id)) return d;
      return null;
   }

   public static int revision() {
      return revision;
   }

   public static void onChange(Runnable r) {
      listeners.add(r);
      if (initialised) r.run();
   }

   // ---- resolve -----------------------------------------------------------------------------------------------

   /** Resolves a theme (its base chain, user tweaks, derivation) into {@code out}. */
   private static final boolean[] RESOLVE_SET = new boolean[Token.COUNT];

   /** Resolves a theme into {@code out}. Render thread only (shares a scratch array; allocates nothing). */
   public static Palette resolve(ThemeDef def, Palette out) {
      boolean[] set = RESOLVE_SET;
      java.util.Arrays.fill(set, false);
      for (Param p : Param.ALL) out.params[p.ordinal()] = (float)p.def;
      layer(def, out, set, 0);
      Map<Param, Float> tweaks = userParams.get(def.id);
      if (tweaks != null) for (Map.Entry<Param, Float> e : tweaks.entrySet()) out.params[e.getKey().ordinal()] = e.getValue();
      if (!def.has(Param.TEXT_SHADOW) && out.flag(Param.LIGHT) && (tweaks == null || !tweaks.containsKey(Param.TEXT_SHADOW))) {
         out.params[Param.TEXT_SHADOW.ordinal()] = 0;
      }
      out.derive(set);
      return out;
   }

   private static void layer(ThemeDef def, Palette out, boolean[] set, int depth) {
      if (def == null || depth > 8) return;
      if (!def.builtIn) {
         ThemeDef base = byId(def.base);
         if (base == null || base == def) base = builtInById(BuiltinThemes.CLASSIC);
         layer(base, out, set, depth + 1);
      }
      for (Token t : Token.ALL) {
         if (def.has(t)) {
            out.colors[t.ordinal()] = def.colors[t.ordinal()];
            set[t.ordinal()] = true;
         }
      }
      for (Param p : Param.ALL) if (def.has(p)) out.params[p.ordinal()] = def.params[p.ordinal()];
   }

   private static ThemeDef builtInById(String id) {
      for (ThemeDef d : builtIns) if (d.id.equals(id)) return d;
      return builtIns.isEmpty() ? BuiltinThemes.create().getFirst() : builtIns.getFirst();
   }

   // ---- apply / preview ---------------------------------------------------------------------------------------

   public static void apply(ThemeDef def) {
      if (def == null) return;
      active = def;
      previewing = null;
      fadeTo(def, true);
      saveState();
      ThemeAmbience.set(effectiveAmbience());
   }

   /** Shows a theme everywhere without keeping it (hover on the Themes screen). */
   public static void preview(ThemeDef def) {
      if (def == null || def == previewing) return;
      previewing = def == active ? null : def;
      fadeTo(def, false);
   }

   public static void endPreview() {
      if (previewing == null) return;
      previewing = null;
      fadeTo(active, false);
   }

   /** Re-resolves the shown theme (after an edit) with no fade. */
   public static void refresh() {
      resolve(shown(), target);
      live.copy(target);
      fading = false;
      if (!Pal.pushed()) Pal.load(live);
      revision++;
      Motion.style(Pal.motion.multiplier);
      notifyListeners();
   }

   private static void fadeTo(ThemeDef def, boolean publish) {
      from.copy(live);
      resolve(def, target);
      fadeStart = Motion.now();
      fadeSeconds = Motion.reduced() || !Motion.plays(com.jfant.specter.anim.Channel.GUI) ? 0 : FADE_SECONDS * Pal.motion.multiplier;
      fading = true;
      publishAfterFade = publish;
      if (fadeSeconds <= 0) frame();
   }

   // ---- world look --------------------------------------------------------------------------------------------

   /** The world look in force: the user's choice, or the active theme's own. */
   public static Param.Ambience effectiveAmbience() {
      if (worldLook != null) return worldLook;
      if (active == null) return Param.Ambience.None;
      Palette p = resolve(active, new Palette());
      return p.choice(Param.AMBIENCE);
   }

   /** null follows the theme. */
   public static Param.Ambience worldLook() {
      return worldLook;
   }

   public static void setWorldLook(Param.Ambience look) {
      worldLook = look;
      saveState();
      ThemeAmbience.set(effectiveAmbience());
   }

   /** One-time move from the old world-look module (it kept its own on/off and preset). */
   public static void migrateWorldLookModule(Param.Ambience look) {
      if (migratedPresets) return;
      migratedPresets = true;
      worldLook = look;
      saveState();
      ThemeAmbience.set(effectiveAmbience());
   }

   public static boolean migratedWorldLookModule() {
      return migratedPresets;
   }

   // ---- user tweaks on built-ins ------------------------------------------------------------------------------

   /** Sets a param for the active theme: edits custom themes, stores a tweak for built-ins. */
   public static void tweak(Param p, double value) {
      ThemeDef def = active;
      if (def == null) return;
      if (def.builtIn) {
         userParams.computeIfAbsent(def.id, k -> new LinkedHashMap<>()).put(p, (float)value);
         saveState();
      } else {
         def.param(p, value);
         markDirty(def);
      }
      refresh();
      publish();
   }

   public static float tweakOf(Param p) {
      Palette pal = Pal.current();
      return pal == null ? (float)p.def : pal.param(p);
   }

   // ---- custom themes -----------------------------------------------------------------------------------------

   public static ThemeDef duplicate(ThemeDef base, String name) {
      String n = uniqueName(ThemeJson.sanitizeName(name));
      ThemeDef def = new ThemeDef(uniqueId(ThemeJson.slug(n)), n, base.description, false, base.builtIn ? base.id : base.base);
      if (!base.builtIn) def.copyFrom(base);
      Map<Param, Float> tweaks = userParams.get(base.id);
      if (tweaks != null) for (Map.Entry<Param, Float> e : tweaks.entrySet()) def.param(e.getKey(), e.getValue());
      customs.add(def);
      sortCustoms();
      saveCustom(def);
      return def;
   }

   /** A whole theme from one colour. */
   public static ThemeDef fromAccent(int accent, boolean light, String name) {
      String n = uniqueName(ThemeJson.sanitizeName(name));
      ThemeDef def = new ThemeDef(uniqueId(ThemeJson.slug(n)), n, "Made from one colour.", false, BuiltinThemes.CLASSIC);
      generate(def, accent, light);
      customs.add(def);
      sortCustoms();
      saveCustom(def);
      return def;
   }

   /** Rebuilds a custom theme's colours from one accent: every other colour override is dropped. */
   public static void regenerate(ThemeDef def, int accent, boolean light) {
      if (def.builtIn) return;
      for (Token t : Token.ALL) def.clearColor(t);
      generate(def, accent, light);
      if (!light) {
         def.clearParam(Param.LIGHT);
         def.clearParam(Param.TEXT_SHADOW);
      }
      changed(def);
   }

   /** Puts a snapshot's overrides back (the editor's "Revert changes"). */
   public static void restore(ThemeDef def, ThemeDef snapshot) {
      if (def.builtIn) return;
      for (Token t : Token.ALL) def.clearColor(t);
      for (Param p : Param.ALL) def.clearParam(p);
      def.base = snapshot.base;
      def.copyFrom(snapshot);
      changed(def);
   }

   private static void generate(ThemeDef def, int accent, boolean light) {
      float[] hsl = Palette.toHsl(accent);
      float h = hsl[0], s = Math.max(0.35F, hsl[1]);
      int accent2 = Palette.hsl(h + 35F / 360F, s, Math.min(0.85F, hsl[2] + 0.08F));
      if (light) {
         def.base(Palette.withAlpha(Palette.hsl(h, 0.35F, 0.95F), 0xE6), Palette.withAlpha(Palette.hsl(h, 0.3F, 0.91F), 0xED),
            Palette.withAlpha(accent, 0x66), accent | 0xFF000000, accent2, Palette.hsl(h, 0.3F, 0.15F), Palette.hsl(h, 0.2F, 0.38F));
         def.flag(Param.LIGHT, true).flag(Param.TEXT_SHADOW, false);
      } else {
         def.base(Palette.withAlpha(Palette.hsl(h, 0.45F, 0.10F), 0xD8), Palette.withAlpha(Palette.hsl(h, 0.5F, 0.06F), 0xE0),
            Palette.withAlpha(accent, 0x80), accent | 0xFF000000, accent2, Palette.hsl(h, 0.35F, 0.95F), Palette.hsl(h, 0.2F, 0.72F));
      }
      def.base = "midnight"; // a base without Classic's fixed purple extras, so everything derives from these colours
      def.param(Param.RADIUS, 6).param(Param.SHADOW, 0.5);
   }

   public static void edit(ThemeDef def, Token t, int argb) {
      if (def.builtIn) return;
      def.color(t, argb);
      changed(def);
   }

   public static void editParam(ThemeDef def, Param p, double value) {
      if (def.builtIn) return;
      def.param(p, value);
      changed(def);
   }

   public static void resetToken(ThemeDef def, Token t) {
      if (def.builtIn) return;
      def.clearColor(t);
      changed(def);
   }

   public static void resetParam(ThemeDef def, Param p) {
      if (def.builtIn) return;
      def.clearParam(p);
      changed(def);
   }

   public static void resetAll(ThemeDef def) {
      if (def.builtIn) return;
      for (Token t : Token.ALL) def.clearColor(t);
      for (Param p : Param.ALL) def.clearParam(p);
      changed(def);
   }

   public static void rename(ThemeDef def, String name) {
      if (def.builtIn) return;
      def.name = uniqueName(ThemeJson.sanitizeName(name), def);
      sortCustoms();
      saveCustom(def);
   }

   public static void delete(ThemeDef def) {
      if (def.builtIn) return;
      customs.remove(def);
      allDirty = true;
      try {
         Files.deleteIfExists(customFile(def).toPath());
      } catch (Exception e) {
         SpecterCore.LOG.warn("Themes: could not delete {}", def.id, e);
      }
      if (active == def) apply(builtInById(BuiltinThemes.CLASSIC));
   }

   public static String export(ThemeDef def) {
      return ThemeJson.write(def);
   }

   public static String exportCompact(ThemeDef def) {
      return ThemeJson.compact(def);
   }

   /** Imports a theme file or share string as a new custom theme. Throws IllegalArgumentException with a readable message. */
   public static ThemeDef importText(String text) {
      ThemeDef read = ThemeJson.read(text, "import");
      String n = uniqueName(read.name);
      ThemeDef def = new ThemeDef(uniqueId(ThemeJson.slug(n)), n, read.description, false, byId(read.base) != null ? read.base : BuiltinThemes.CLASSIC);
      def.copyFrom(read);
      customs.add(def);
      sortCustoms();
      saveCustom(def);
      return def;
   }

   private static void changed(ThemeDef def) {
      markDirty(def);
      if (shown() == def) {
         refresh();
         publish();
      }
   }

   private static void markDirty(ThemeDef def) {
      dirtyCustom = def;
      saveCustomAt = System.currentTimeMillis() + 1000;
   }

   private static String uniqueName(String name) {
      return uniqueName(name, null);
   }

   private static String uniqueName(String name, ThemeDef self) {
      String n = name;
      for (int i = 2; nameTaken(n, self); i++) n = name + " (" + i + ")";
      return n;
   }

   private static boolean nameTaken(String name, ThemeDef self) {
      for (ThemeDef d : all()) if (d != self && d.name.equalsIgnoreCase(name)) return true;
      return false;
   }

   private static String uniqueId(String slug) {
      String id = "custom:" + slug;
      for (int i = 2; byId(id) != null; i++) id = "custom:" + slug + "-" + i;
      return id;
   }

   private static void sortCustoms() {
      customs.sort(Comparator.comparing(d -> d.name.toLowerCase(Locale.ROOT)));
      allDirty = true;
   }

   // ---- persistence -------------------------------------------------------------------------------------------

   private static File folder() {
      return new File(SpecterCore.FOLDER, "themes");
   }

   private static File customFile(ThemeDef def) {
      return new File(new File(folder(), "custom"), def.id.substring(def.id.indexOf(':') + 1) + ".json");
   }

   private static void loadCustoms() {
      customs.clear();
      allDirty = true;
      File[] files = new File(folder(), "custom").listFiles((dir, name) -> name.endsWith(".json"));
      if (files == null) return;
      for (File f : files) {
         try {
            String id = "custom:" + f.getName().substring(0, f.getName().length() - 5);
            ThemeDef read = ThemeJson.read(Files.readString(f.toPath(), StandardCharsets.UTF_8), id);
            ThemeDef def = new ThemeDef(id, read.name, read.description, false, read.base);
            def.copyFrom(read);
            customs.add(def);
         } catch (Exception e) {
            SpecterCore.LOG.warn("Themes: skipped {} ({})", f.getName(), e.getMessage());
         }
      }
      sortCustoms();
   }

   private static void saveCustom(ThemeDef def) {
      if (def.builtIn) return;
      try {
         File f = customFile(def);
         f.getParentFile().mkdirs();
         Files.writeString(f.toPath(), ThemeJson.write(def), StandardCharsets.UTF_8);
      } catch (Exception e) {
         SpecterCore.LOG.warn("Themes: could not save {}", def.id, e);
      }
   }

   /** @return the saved active theme id (Classic on first run) */
   private static String loadState() {
      File f = new File(folder(), "state.json");
      if (!f.exists()) return BuiltinThemes.CLASSIC;
      try {
         JsonElement e = JsonParser.parseString(Files.readString(f.toPath(), StandardCharsets.UTF_8));
         if (!e.isJsonObject()) return BuiltinThemes.CLASSIC;
         JsonObject o = e.getAsJsonObject();
         migratedPresets = o.has("migratedWorldLook") && o.get("migratedWorldLook").getAsBoolean();
         worldLook = null;
         if (o.has("worldLook") && o.get("worldLook").isJsonPrimitive()) {
            String v = o.get("worldLook").getAsString();
            for (Param.Ambience a : Param.Ambience.values()) if (a.name().equalsIgnoreCase(v)) worldLook = a;
         }
         userParams.clear();
         if (o.has("tweaks") && o.get("tweaks").isJsonObject()) {
            for (Map.Entry<String, JsonElement> t : o.getAsJsonObject("tweaks").entrySet()) {
               if (!t.getValue().isJsonObject()) continue;
               Map<Param, Float> map = new LinkedHashMap<>();
               for (Map.Entry<String, JsonElement> pv : t.getValue().getAsJsonObject().entrySet()) {
                  Param p = Param.byKey(pv.getKey());
                  if (p != null && pv.getValue().isJsonPrimitive()) {
                     try {
                        map.put(p, (float)Math.clamp(pv.getValue().getAsDouble(), p.kind == Param.Kind.ENUM ? 0 : p.min, p.kind == Param.Kind.ENUM ? p.choices().length - 1 : p.max));
                     } catch (RuntimeException ignored) {
                     }
                  }
               }
               if (!map.isEmpty()) userParams.put(t.getKey(), map);
            }
         }
         return o.has("active") ? o.get("active").getAsString() : BuiltinThemes.CLASSIC;
      } catch (Exception ex) {
         SpecterCore.LOG.warn("Themes: could not read state.json ({})", ex.getMessage());
         return BuiltinThemes.CLASSIC;
      }
   }

   private static void saveState() {
      JsonObject o = new JsonObject();
      o.addProperty("format", 1);
      o.addProperty("active", active == null ? BuiltinThemes.CLASSIC : active.id);
      o.addProperty("worldLook", worldLook == null ? "theme" : worldLook.name());
      o.addProperty("migratedWorldLook", migratedPresets);
      JsonObject tweaks = new JsonObject();
      for (Map.Entry<String, Map<Param, Float>> t : userParams.entrySet()) {
         JsonObject m = new JsonObject();
         for (Map.Entry<Param, Float> pv : t.getValue().entrySet()) m.addProperty(pv.getKey().key, pv.getValue());
         tweaks.add(t.getKey(), m);
      }
      o.add("tweaks", tweaks);
      String json = GSON.toJson(o);
      try {
         File f = new File(folder(), "state.json");
         f.getParentFile().mkdirs();
         Files.writeString(f.toPath(), json, StandardCharsets.UTF_8);
      } catch (Exception e) {
         SpecterCore.LOG.warn("Themes: could not save state.json", e);
      }
   }

   // ---- listeners and the Specter+ bridge ---------------------------------------------------------------------

   private static void notifyListeners() {
      for (Runnable r : listeners) {
         try {
            r.run();
         } catch (RuntimeException e) {
            SpecterCore.LOG.warn("Themes: listener failed", e);
         }
      }
   }

   /**
    * Publishes the resolved active palette as one System property string (never per frame). Specter+ polls it by
    * reference and follows the theme; unknown keys are ignored on its side.
    */
   public static void publish() {
      Palette p = resolve(active, new Palette());
      StringBuilder sb = new StringBuilder(2048);
      sb.append("rev=").append(++revision);
      sb.append(";id=").append(active.id.replace(';', '_').replace('=', '_'));
      sb.append(";shape=").append(p.<Param.Shape>choice(Param.SHAPE).name().toLowerCase(Locale.ROOT));
      sb.append(";font=").append(p.<Param.FontChoice>choice(Param.FONT).name().toLowerCase(Locale.ROOT));
      for (Param q : Param.ALL) {
         if (q == Param.SHAPE || q == Param.FONT) continue;
         sb.append(';').append(q.key).append('=');
         switch (q.kind) {
            case FLOAT -> sb.append(Math.round(p.param(q) * 1000) / 1000.0);
            case BOOL -> sb.append(p.flag(q) ? '1' : '0');
            case ENUM -> sb.append(p.choice(q).name().toLowerCase(Locale.ROOT));
         }
      }
      for (Token t : Token.ALL) sb.append(";c.").append(t.key).append('=').append(String.format(Locale.ROOT, "%08X", p.get(t)));
      System.setProperty(PROPERTY, sb.toString());
   }
}
