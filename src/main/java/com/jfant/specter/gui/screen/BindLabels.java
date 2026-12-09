package com.jfant.specter.gui.screen;

import com.jfant.specter.core.systems.modules.Module;
import java.util.IdentityHashMap;
import java.util.Map;

/** Module bind labels for cards ("R", "Ctrl + G"), refreshed twice a second instead of built every frame. */
final class BindLabels {
   private static final long REFRESH_MS = 500L;
   private static final Map<Module, Entry> cache = new IdentityHashMap<>();

   private static final class Entry {
      String label;
      long at;
   }

   private BindLabels() {
   }

   static String of(Module module) {
      long now = System.currentTimeMillis();
      Entry e = cache.get(module);
      if (e == null) {
         e = new Entry();
         cache.put(module, e);
      } else if (now - e.at < REFRESH_MS) {
         return e.label;
      }

      e.label = module.keybind.toString();
      e.at = now;
      return e.label;
   }
}
