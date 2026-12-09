package com.jfant.specter.gui.screen;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.jfant.specter.core.SpecterCore;
import com.jfant.specter.core.systems.modules.Module;
import com.jfant.specter.core.systems.modules.Modules;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Small GUI memory between sessions: recent modules, the Window layout's category, view and sort. specter/gui-state.json. */
final class GuiState {
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   private static final Map<String, String> values = new LinkedHashMap<>();
   private static boolean loaded;
   private static boolean dirty;

   private GuiState() {
   }

   private static File file() {
      return new File(new File(SpecterCore.FOLDER, "specter"), "gui-state.json");
   }

   static void load() {
      if (loaded) return;
      loaded = true;
      File f = file();
      if (!f.exists()) return;
      try {
         JsonElement e = JsonParser.parseString(Files.readString(f.toPath(), StandardCharsets.UTF_8));
         if (!e.isJsonObject()) return;
         JsonObject o = e.getAsJsonObject();
         for (Map.Entry<String, JsonElement> en : o.entrySet()) {
            if (en.getValue().isJsonPrimitive()) values.put(en.getKey(), en.getValue().getAsString());
         }
         if (o.has("recent") && o.get("recent").isJsonArray()) {
            List<Module> recent = new ArrayList<>();
            for (JsonElement r : o.getAsJsonArray("recent")) {
               Module m = Modules.get().get(r.getAsString());
               if (m != null && !m.hiddenInGui) recent.add(m);
            }
            Recent.set(recent);
         }
      } catch (Exception ex) {
         SpecterCore.LOG.warn("Couldn't read the GUI state ({})", ex.getMessage());
      }
   }

   static String get(String key, String def) {
      load();
      return values.getOrDefault(key, def);
   }

   static void put(String key, String value) {
      load();
      if (!value.equals(values.put(key, value))) dirty = true;
   }

   static void changed() {
      dirty = true;
   }

   static void save() {
      if (!dirty) return;
      dirty = false;
      JsonObject o = new JsonObject();
      o.addProperty("format", 1);
      for (Map.Entry<String, String> en : values.entrySet()) {
         if (!en.getKey().equals("format")) o.addProperty(en.getKey(), en.getValue());
      }
      JsonArray recent = new JsonArray();
      for (Module m : Recent.list()) recent.add(m.name);
      o.add("recent", recent);
      try {
         File f = file();
         f.getParentFile().mkdirs();
         Files.writeString(f.toPath(), GSON.toJson(o), StandardCharsets.UTF_8);
      } catch (Exception ex) {
         SpecterCore.LOG.warn("Couldn't save the GUI state", ex);
      }
   }
}
