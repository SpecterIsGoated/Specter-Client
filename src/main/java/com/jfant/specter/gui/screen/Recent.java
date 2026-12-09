package com.jfant.specter.gui.screen;

import com.jfant.specter.core.systems.modules.Module;
import java.util.ArrayList;
import java.util.List;

/** The modules whose settings were opened most recently (newest first). */
final class Recent {
   static final int MAX = 8;
   private static final List<Module> list = new ArrayList<>();

   private Recent() {
   }

   static void touch(Module module) {
      list.remove(module);
      list.addFirst(module);
      while (list.size() > MAX) list.removeLast();
      GuiState.changed();
   }

   static List<Module> list() {
      return list;
   }

   static void set(List<Module> modules) {
      list.clear();
      for (Module m : modules) if (m != null && !list.contains(m) && list.size() < MAX) list.add(m);
   }
}
