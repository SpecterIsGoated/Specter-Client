package com.jfant.specter;

import com.jfant.specter.core.systems.modules.Module;
import com.jfant.specter.modules.CaveAnalyzer;
import com.jfant.specter.modules.DrillTunnelFinderEsp;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.SharedConstants;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** modules.nbt rewrites: Cave & Tunnel Finder split back into its two modules, Block Update Finder renamed. */
class SavedModuleSplitTest {
   @TempDir
   Path dir;

   @BeforeAll
   static void boot() {
      SharedConstants.tryDetectVersion();
      Bootstrap.bootStrap();
      // the Orbit event bus needs this before a module's helpers subscribe anything
      com.jfant.specter.core.SpecterCore.EVENT_BUS.registerLambdaFactory("com.jfant.specter",
         (lookupInMethod, klass) -> (java.lang.invoke.MethodHandles.Lookup) lookupInMethod.invoke(null, klass, java.lang.invoke.MethodHandles.lookup()));
   }

   private static CompoundTag setting(String name, Object value) {
      CompoundTag t = new CompoundTag();
      t.putString("name", name);
      if (value instanceof Boolean b) t.putBoolean("value", b);
      else t.putInt("value", (Integer) value);
      return t;
   }

   private static CompoundTag module(String name, boolean active, CompoundTag... settings) {
      CompoundTag m = new CompoundTag();
      m.putString("name", name);
      m.putBoolean("active", active);
      ListTag list = new ListTag();
      for (CompoundTag s : settings) list.add(s);
      CompoundTag group = new CompoundTag();
      group.putString("name", "Detection");
      group.put("settings", list);
      ListTag groups = new ListTag();
      groups.add(group);
      CompoundTag st = new CompoundTag();
      st.put("groups", groups);
      m.put("settings", st);
      return m;
   }

   private Path write(CompoundTag... modules) throws Exception {
      ListTag list = new ListTag();
      for (CompoundTag m : modules) list.add(m);
      CompoundTag root = new CompoundTag();
      root.put("modules", list);
      Path file = this.dir.resolve("modules.nbt");
      NbtIo.write(root, file);
      return file;
   }

   private static CompoundTag find(Path file, String name) throws Exception {
      for (var t : NbtIo.read(file).getListOrEmpty("modules")) {
         if (t instanceof CompoundTag m && m.getStringOr("name", "").equals(name)) return m;
      }
      return null;
   }

   private static void load(Module module, CompoundTag saved) {
      module.settings.fromTag(saved.getCompoundOrEmpty("settings"));
   }

   @Test
   void splitCarriesValuesAndOnlyTheUsedHalfIsOn() throws Exception {
      Path file = this.write(module("cave-tunnel-finder", true,
         setting("caves", false), setting("range", 9), setting("max-shown", 4), setting("min-tunnel", 20), setting("min-cave-size", 900)));
      SpecterClientAddon.splitSavedModule(file, SpecterClientAddon.CTF, SpecterClientAddon.CTF_PARTS, SpecterClientAddon.CTF_TOGGLES, SpecterClientAddon.CTF_RENAMES);

      assertTrue(Files.exists(this.dir.resolve("modules.nbt.before-cave-tunnel-finder-split.bak")));
      assertEquals(null, find(file, "cave-tunnel-finder"));
      CompoundTag cave = find(file, "cave-analyzer"), drill = find(file, "drill-tunnel-finder-esp");
      assertFalse(cave.getBooleanOr("active", true));
      assertTrue(drill.getBooleanOr("active", false));

      CaveAnalyzer ca = new CaveAnalyzer();
      load(ca, cave);
      assertEquals(9, ca.settings.get("range").get());
      assertEquals(4, ca.settings.get("max-caves").get());
      assertEquals(900, ca.settings.get("min-cave-size").get());
      DrillTunnelFinderEsp dt = new DrillTunnelFinderEsp();
      load(dt, drill);
      assertEquals(9, dt.settings.get("range").get());
      assertEquals(4, dt.settings.get("max-tunnels").get());
      assertEquals(20, dt.settings.get("min-tunnel").get());

      // running again changes nothing
      byte[] before = Files.readAllBytes(file);
      SpecterClientAddon.splitSavedModule(file, SpecterClientAddon.CTF, SpecterClientAddon.CTF_PARTS, SpecterClientAddon.CTF_TOGGLES, SpecterClientAddon.CTF_RENAMES);
      assertTrue(java.util.Arrays.equals(before, Files.readAllBytes(file)));
   }

   @Test
   void preMergeSavesLoadUnchanged() {
      // keys of the original two modules are the current keys again
      CaveAnalyzer ca = new CaveAnalyzer();
      load(ca, module("cave-analyzer", false, setting("max-caves", 3), setting("min-y", -20)));
      assertEquals(3, ca.settings.get("max-caves").get());
      assertEquals(-20, ca.settings.get("min-y").get());
      DrillTunnelFinderEsp dt = new DrillTunnelFinderEsp();
      load(dt, module("drill-tunnel-finder-esp", false, setting("max-tunnels", 2), setting("skip-own", false)));
      assertEquals(2, dt.settings.get("max-tunnels").get());
      assertEquals(false, dt.settings.get("skip-own").get());
   }

   @Test
   void renameKeepsEverything() throws Exception {
      Path file = this.write(module("block-update-finder", true, setting("range", 5)));
      SpecterClientAddon.renameSavedModule(file, "block-update-finder", "activity-debug");
      assertEquals(null, find(file, "block-update-finder"));
      CompoundTag m = find(file, "activity-debug");
      assertTrue(m.getBooleanOr("active", false));
      assertTrue(Files.exists(this.dir.resolve("modules.nbt.before-activity-debug-rename.bak")));
   }
}
