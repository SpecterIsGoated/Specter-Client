package com.jfant.specter.gui.theme;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Locale;
import java.util.Map;

/** Theme files and share strings. Only what a theme states is written, so a custom theme keeps following its base. */
public final class ThemeJson {
   public static final String COMPACT_PREFIX = "specter-theme:1:";
   public static final int MAX_BYTES = 16 * 1024;
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

   private ThemeJson() {
   }

   public static String write(ThemeDef def) {
      JsonObject o = new JsonObject();
      o.addProperty("format", 1);
      o.addProperty("name", def.name);
      o.addProperty("base", def.builtIn ? def.id : (def.base == null ? BuiltinThemes.CLASSIC : def.base));
      if (def.description != null && !def.description.isEmpty()) o.addProperty("description", def.description);
      JsonObject colors = new JsonObject();
      for (Token t : Token.ALL) {
         if (def.has(t)) colors.addProperty(t.key, String.format(Locale.ROOT, "#%08X", def.colors[t.ordinal()]));
      }
      o.add("colors", colors);
      JsonObject params = new JsonObject();
      for (Param p : Param.ALL) {
         if (!def.has(p)) continue;
         float v = def.params[p.ordinal()];
         switch (p.kind) {
            case FLOAT -> params.addProperty(p.key, Math.round(v * 1000) / 1000.0);
            case BOOL -> params.addProperty(p.key, v >= 0.5F);
            case ENUM -> params.addProperty(p.key, p.choices()[Math.clamp(Math.round(v), 0, p.choices().length - 1)].name().toLowerCase(Locale.ROOT));
         }
      }
      o.add("params", params);
      return GSON.toJson(o);
   }

   public static String compact(ThemeDef def) {
      String json = write(def).replaceAll("\\s*\\n\\s*", "");
      return COMPACT_PREFIX + Base64.getEncoder().encodeToString(json.getBytes(StandardCharsets.UTF_8));
   }

   /**
    * Reads a theme file or share string into a new custom theme (id still to be made unique by the caller).
    * @throws IllegalArgumentException with a message fit for a toast
    */
   public static ThemeDef read(String text, String id) {
      if (text == null || text.isBlank()) throw new IllegalArgumentException("The clipboard is empty.");
      text = text.trim();
      if (text.length() > MAX_BYTES * 2) throw new IllegalArgumentException("That is too long to be a theme.");
      if (text.startsWith(COMPACT_PREFIX)) {
         try {
            text = new String(Base64.getDecoder().decode(text.substring(COMPACT_PREFIX.length()).trim()), StandardCharsets.UTF_8);
         } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("The theme code is damaged (bad base64).");
         }
      }
      if (text.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) throw new IllegalArgumentException("That is too long to be a theme.");
      JsonObject o;
      try {
         JsonElement e = JsonParser.parseString(text);
         if (!e.isJsonObject()) throw new IllegalArgumentException("That is not a Specter theme.");
         o = e.getAsJsonObject();
      } catch (RuntimeException e) {
         if (e instanceof IllegalArgumentException iae && iae.getMessage() != null && iae.getMessage().startsWith("That")) throw iae;
         throw new IllegalArgumentException("That is not a Specter theme (not JSON).");
      }
      if (!o.has("colors") && !o.has("params") && !o.has("base")) throw new IllegalArgumentException("That is not a Specter theme.");

      String name = sanitizeName(str(o, "name", "Imported theme"));
      String base = str(o, "base", BuiltinThemes.CLASSIC).toLowerCase(Locale.ROOT);
      ThemeDef def = new ThemeDef(id, name, str(o, "description", ""), false, base);
      if (o.has("colors") && o.get("colors").isJsonObject()) {
         for (Map.Entry<String, JsonElement> en : o.getAsJsonObject("colors").entrySet()) {
            Token t = Token.byKey(en.getKey());
            if (t == null || !en.getValue().isJsonPrimitive()) continue;
            Integer c = parseColor(en.getValue().getAsString());
            if (c == null) throw new IllegalArgumentException("Colour \"" + en.getKey() + "\" is not #RRGGBB or #AARRGGBB.");
            def.color(t, c);
         }
      }
      if (o.has("params") && o.get("params").isJsonObject()) {
         for (Map.Entry<String, JsonElement> en : o.getAsJsonObject("params").entrySet()) {
            Param p = Param.byKey(en.getKey());
            if (p == null || !en.getValue().isJsonPrimitive()) continue;
            try {
               switch (p.kind) {
                  case FLOAT -> def.param(p, en.getValue().getAsDouble());
                  case BOOL -> def.flag(p, en.getValue().getAsBoolean());
                  case ENUM -> {
                     String v = en.getValue().getAsString();
                     for (Enum<?> choice : p.choices()) {
                        if (choice.name().equalsIgnoreCase(v)) def.choice(p, choice);
                     }
                  }
               }
            } catch (RuntimeException ignored) {
               // a wrong type for one param is skipped, the rest still loads
            }
         }
      }
      // old files may carry the world look at the top level
      if (o.has("ambience") && o.get("ambience").isJsonPrimitive()) {
         for (Param.Ambience a : Param.Ambience.values()) {
            if (a.name().equalsIgnoreCase(o.get("ambience").getAsString())) def.choice(Param.AMBIENCE, a);
         }
      }
      return def;
   }

   public static Integer parseColor(String s) {
      if (s == null) return null;
      s = s.trim();
      if (s.startsWith("#")) s = s.substring(1);
      if (s.length() != 6 && s.length() != 8) return null;
      try {
         long v = Long.parseLong(s, 16);
         return s.length() == 6 ? (int)(0xFF000000L | v) : (int)v;
      } catch (NumberFormatException e) {
         return null;
      }
   }

   public static String sanitizeName(String name) {
      name = name == null ? "" : name.replaceAll("[\\p{Cntrl}]", "").trim();
      if (name.isEmpty()) name = "Custom theme";
      return name.length() > 32 ? name.substring(0, 32).trim() : name;
   }

   /** A filesystem-safe id for a name ("My Midnight" -> "my-midnight"). */
   public static String slug(String name) {
      String s = name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("^-+|-+$", "");
      return s.isEmpty() ? "theme" : (s.length() > 32 ? s.substring(0, 32) : s);
   }

   private static String str(JsonObject o, String key, String def) {
      try {
         return o.has(key) && o.get(key).isJsonPrimitive() ? o.get(key).getAsString() : def;
      } catch (RuntimeException e) {
         return def;
      }
   }
}
