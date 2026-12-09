package com.jfant.specter;

import net.minecraft.nbt.Tag;
import java.util.Map;
import com.jfant.specter.auto.AutoModules;
import com.jfant.specter.commands.AntiVanishCommand;
import com.jfant.specter.commands.BaseEspCommand;
import com.jfant.specter.commands.SusChunksCommand;
import com.jfant.specter.commands.SusFindsCommand;
import com.jfant.specter.commands.TimeSetCommand;
import com.jfant.specter.core.SpecterCore;
import com.jfant.specter.core.commands.Commands;
import com.jfant.specter.core.gui.GuiThemes;
import com.jfant.specter.core.systems.modules.Category;
import com.jfant.specter.core.systems.modules.Modules;
import com.jfant.specter.fx.WorldFx;
import com.jfant.specter.gui.SpecterGuiTheme;
import com.jfant.specter.modules.AhSniper;
import com.jfant.specter.modules.AimAssist;
import com.jfant.specter.modules.Aimbot;
import com.jfant.specter.modules.AnchorPvp;
import com.jfant.specter.modules.AntiVanish;
import com.jfant.specter.modules.AnticheatAlerts;
import com.jfant.specter.modules.ArmorHud;
import com.jfant.specter.modules.Atmosphere;
import com.jfant.specter.modules.AutoReconnect;
import com.jfant.specter.modules.AutoRelog;
import com.jfant.specter.modules.AutoSell;
import com.jfant.specter.modules.BaseEsp;
import com.jfant.specter.modules.Bioluminescence;
import com.jfant.specter.modules.BlockUpdateFinder;
import com.jfant.specter.modules.CaveAnalyzer;
import com.jfant.specter.modules.DrillTunnelFinderEsp;
import com.jfant.specter.modules.ColorGrading;
import com.jfant.specter.modules.Crosshair;
import com.jfant.specter.modules.CrystalPvp;
import com.jfant.specter.modules.CustomFov;
import com.jfant.specter.modules.DebrisFinder;
import com.jfant.specter.modules.DrownedDripstone;
import com.jfant.specter.modules.FakeBanScreen;
import com.jfant.specter.modules.GhostFreecam;
import com.jfant.specter.modules.GhostFreelook;
import com.jfant.specter.modules.HitEffects;
import com.jfant.specter.modules.JetMech;
import com.jfant.specter.modules.Relics;
import com.jfant.specter.modules.Halo;
import com.jfant.specter.modules.AngelWings;
import com.jfant.specter.modules.DeathAnimations;
import com.jfant.specter.modules.ItemPhysics;
import com.jfant.specter.modules.ItemEsp;
import com.jfant.specter.modules.ItemNametags;
import com.jfant.specter.modules.ElytraSaver;
import com.jfant.specter.modules.LegitAutoTool;
import com.jfant.specter.modules.SpearLunge;
import com.jfant.specter.modules.AutoCliper;
import com.jfant.specter.modules.DonutPhone;
import com.jfant.specter.modules.WebBrowse;
import com.jfant.specter.phone.PhoneOS;
import com.jfant.specter.modules.HoleEsp;
import com.jfant.specter.modules.HomeMethod;
import com.jfant.specter.modules.HotbarScale;
import com.jfant.specter.modules.HumanTotem;
import com.jfant.specter.modules.InventoryCounter;
import com.jfant.specter.modules.InventoryScale;
import com.jfant.specter.modules.JumpReset;
import com.jfant.specter.modules.KeyThrow;
import com.jfant.specter.modules.LightDebug;
import com.jfant.specter.modules.MaceSwap;
import com.jfant.specter.modules.MarineLayer;
import com.jfant.specter.modules.MediaBaseFinder;
import com.jfant.specter.modules.ModuleList;
import com.jfant.specter.modules.NameProtectPlus;
import com.jfant.specter.modules.NebulaNight;
import com.jfant.specter.modules.NoInvLeak;
import com.jfant.specter.modules.OpponentStats;
import com.jfant.specter.modules.OrderAhTrader;
import com.jfant.specter.modules.PearlMethod;
import com.jfant.specter.modules.PlayerDetection;
import com.jfant.specter.modules.PrimeChunkFinder;
import com.jfant.specter.modules.PingSystem;
import com.jfant.specter.modules.Reach;
import com.jfant.specter.modules.RealisticRain;
import com.jfant.specter.modules.RedstoneOptimizer;
import com.jfant.specter.modules.RenderReset;
import com.jfant.specter.modules.ShieldBreaker;
import com.jfant.specter.modules.SkyLyrics;
import com.jfant.specter.modules.Skyboxes;
import com.jfant.specter.modules.Snowfall;
import com.jfant.specter.modules.SoundDetector;
import com.jfant.specter.modules.SpawnerNotifier;
import com.jfant.specter.modules.SpawnerProtect;
import com.jfant.specter.modules.SpotifyHud;
import com.jfant.specter.modules.StaffWatch;
import com.jfant.specter.modules.StasisFinder;
import com.jfant.specter.modules.SusAreaAnalyzer;
import com.jfant.specter.modules.SusChunkFinderV2;
import com.jfant.specter.modules.SusFinds;
import com.jfant.specter.modules.SusChunks;
import com.jfant.specter.modules.ViewModel;
import com.jfant.specter.modules.NoRender;
import com.jfant.specter.modules.TimeSet;
import com.jfant.specter.modules.TotemCounter;
import com.jfant.specter.modules.Triggerbot;
import com.jfant.specter.modules.VisualPresets;
import com.jfant.specter.modules.WTap;
import com.jfant.specter.modules.WhereAreYou;
import com.jfant.specter.move.MoveModules;
import com.jfant.specter.notify.NotificationOverlay;
import com.jfant.specter.util.Leaving;
import com.mojang.logging.LogUtils;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.world.item.Items;
import org.slf4j.Logger;

public final class SpecterClientAddon {
   public static final Logger LOG = LogUtils.getLogger();
   public static final Category BASES = new Category("Base Finding", () -> Items.ECHO_SHARD.getDefaultInstance());
   public static final Category ESP = new Category("ESP", () -> Items.ENDER_EYE.getDefaultInstance());
   public static final Category DONUT = new Category("Donut", () -> Items.GOLD_INGOT.getDefaultInstance());
   public static final Category HUD = new Category("HUD", () -> Items.SPYGLASS.getDefaultInstance());
   public static final Category TOOLS = new Category("Tools", () -> Items.COMPASS.getDefaultInstance());
   public static final Category PVP = new Category("PVP", () -> Items.DIAMOND_SWORD.getDefaultInstance());
   public static final Category VISUALS = new Category("Visuals", () -> Items.AMETHYST_SHARD.getDefaultInstance());
   public static final Category BLATANT = new Category("Blatant", () -> Items.NETHERITE_SWORD.getDefaultInstance());

   // the retired Cave & Tunnel Finder and the two modules it is split back into (see init)
   static final String CTF = "cave-tunnel-finder";
   static final String[] CTF_PARTS = {"cave-analyzer", "drill-tunnel-finder-esp"};
   static final String[] CTF_TOGGLES = {"caves", "tunnels"};
   @SuppressWarnings("unchecked")
   static final Map<String, String>[] CTF_RENAMES = new Map[] {Map.of("max-shown", "max-caves"), Map.of("max-shown", "max-tunnels", "tunnel-color", "color")};

   private SpecterClientAddon() {
   }

   public static void init() {
      LOG.info("Initializing Specter Client");
      com.jfant.specter.gui.theme.Themes.init();
      // Trader ESP became part of Base ESP (Entities): carry its saved choices over before modules load
      mergeSavedModule(
         "trader-esp",
         "base-esp",
         Map.of(
            "wandering-traders", "wandering-traders",
            "llamas", "llamas",
            "side-color", "trader-side-color",
            "line-color", "trader-line-color"
         ),
         false
      );
      // targets, switch-back and debug moved from each PvP module to the shared Combat page
      liftCombatSettings(
         "combat",
         new String[] {"aimbot", "aim-assist", "triggerbot", "crystal-pvp", "anchor-pvp", "mace-swap", "shield-breaker", "spear-lunge", "key-throw", "w-tap", "jump-reset"},
         Map.of("players", "players", "hostiles", "hostiles", "invisible", "invisible", "switch-back", "switch-back", "debug", "debug")
      );
      // Swing Speed became part of View Model
      mergeSavedModule("swing-speed", "view-model", Map.of("level", "swing-speed"), true);
      // Cave & Tunnel Finder is split back into Cave Analyzer and Drill Tunnel Finder Esp (owner: two modules). The old
      // forward merge is gone for good; values saved under cave-tunnel-finder flow back into the two original ids.
      splitSavedModule(CTF, CTF_PARTS, CTF_TOGGLES, CTF_RENAMES);
      // Block Update Finder is now Activity Debug (its id comes from the name): settings, bind and on/off carry over
      renameSavedModule("block-update-finder", "activity-debug");
      GuiThemes.add(new SpecterGuiTheme());
      Modules.get().add(new SusChunks());
      Modules.get().add(new BaseEsp());
      Modules.get().add(new com.jfant.specter.modules.NameIntel());
      Modules.get().add(new HoleEsp());
      Modules.get().add(new SpawnerNotifier());
      Modules.get().add(new StasisFinder());
      Modules.get().add(new SoundDetector());
      Modules.get().add(new SpawnerProtect());
      Modules.get().add(new DrownedDripstone());
      Modules.get().add(new PlayerDetection());
      Modules.get().add(new RenderReset());
      Modules.get().add(new BlockUpdateFinder());
      Memory.init();
      Leaving.init();
      Modules.get().add(new MediaBaseFinder());
      Modules.get().add(new DebrisFinder());
      Modules.get().add(new WhereAreYou());
      Modules.get().add(new SpotifyHud());
      Modules.get().add(new StaffWatch());
      Modules.get().add(new AntiVanish());
      Modules.get().add(new AnticheatAlerts());
      Modules.get().add(new ModuleList());
      Modules.get().add(new NebulaNight());
      Modules.get().add(new Atmosphere());
      Modules.get().add(new Crosshair());
      Modules.get().add(new HitEffects());
      Modules.get().add(new SkyLyrics());
      Modules.get().add(new TimeSet());
      Modules.get().add(new GhostFreecam());
      Modules.get().add(new GhostFreelook());
      Modules.get().add(new InventoryScale());
      Modules.get().add(new HotbarScale());
      Modules.get().add(new LightDebug());
      Modules.get().add(new PrimeChunkFinder());
      Modules.get().add(new CaveAnalyzer());
      Modules.get().add(new DrillTunnelFinderEsp());
      Modules.get().add(new SusAreaAnalyzer());
      Modules.get().add(new SusChunkFinderV2());
      Modules.get().add(new SusFinds());
      Modules.get().add(new AhSniper());
      Modules.get().add(new AutoSell());
      Modules.get().add(new OrderAhTrader());
      Modules.get().add(new NameProtectPlus());
      Modules.get().add(new NoInvLeak());
      Modules.get().add(new AutoRelog());
      Modules.get().add(new AutoReconnect());
      Modules.get().add(new HomeMethod());
      Modules.get().add(new PearlMethod());
      Modules.get().add(new ViewModel());
      Modules.get().add(new com.jfant.specter.modules.BlockHighlight());
      Modules.get().add(new com.jfant.specter.modules.JumpCircles());
      Modules.get().add(new com.jfant.specter.modules.Trail());
      Modules.get().add(new com.jfant.specter.modules.Fireflies());
      Modules.get().add(new com.jfant.specter.modules.CombatSettings());
      Modules.get().add(new NoRender());
      Modules.get().add(new FakeBanScreen());
      Modules.get().add(new HumanTotem());
      Modules.get().add(new CrystalPvp());
      Modules.get().add(new AnchorPvp());
      Modules.get().add(new OpponentStats());
      Modules.get().add(new TotemCounter());
      Modules.get().add(new com.jfant.specter.modules.CombatStrip());
      Modules.get().add(new ArmorHud());
      Modules.get().add(new InventoryCounter());
      Modules.get().add(new Triggerbot());
      Modules.get().add(new AimAssist());
      Modules.get().add(new WTap());
      Modules.get().add(new JumpReset());
      Modules.get().add(new ShieldBreaker());
      Modules.get().add(new MaceSwap());
      Modules.get().add(new KeyThrow());
      Modules.get().add(new Aimbot());
      Modules.get().add(new Reach());
      Modules.get().add(new Bioluminescence());
      Modules.get().add(new MarineLayer());
      Modules.get().add(new ColorGrading());
      Modules.get().add(new CustomFov());
      Modules.get().add(new Snowfall());
      Modules.get().add(new Skyboxes());
      Modules.get().add(new com.jfant.specter.modules.DimensionSky());
      Modules.get().add(new VisualPresets());
      Modules.get().add(new RedstoneOptimizer());
      Modules.get().add(new PingSystem());
      Modules.get().add(new RealisticRain());
      Modules.get().add(new JetMech());
      Modules.get().add(new Relics());
      Modules.get().add(new Halo());
      Modules.get().add(new AngelWings());
      Modules.get().add(new DeathAnimations());
      Modules.get().add(new ItemPhysics());
      Modules.get().add(new ItemEsp());
      Modules.get().add(new ItemNametags());
      Modules.get().add(new ElytraSaver());
      Modules.get().add(new LegitAutoTool());
      Modules.get().add(new SpearLunge());
      Modules.get().add(new AutoCliper());
      Modules.get().add(new DonutPhone());
      Modules.get().add(new WebBrowse());
      PhoneOS.init();
      NotificationOverlay.init();
      WorldFx.init();
      AutoModules.register();
      MoveModules.register();
      Commands.add(new SusChunksCommand());
      Commands.add(new SusFindsCommand());
      Commands.add(new BaseEspCommand());
      Commands.add(new com.jfant.specter.commands.NameIntelCommand());
      Commands.add(new AntiVanishCommand());
      Commands.add(new TimeSetCommand());
      Commands.add(new com.jfant.specter.commands.CavesCommand());
   }

   /**
    * Folds a retired module into another one in modules.nbt: copies the listed saved settings of {@code from} (old key to
    * new key) into {@code into}'s saved settings and drops {@code from}. Keeps a .bak of the file. Does nothing when
    * {@code from} was never saved, so it is safe to run on every start.
    */
   /**
    * Lifts per-module combat settings (targets, switch-back, debug) into the new shared "combat" module the first time
    * it is created, so a player's old choices carry over. {@code keys} maps saved key -> combat key; for each key the
    * first listed module that saved it wins, and debug is on if any module had it on. Does nothing once the combat
    * module has an entry of its own.
    */
   private static void liftCombatSettings(String into, String[] sources, Map<String, String> keys) {
      for (Path file : savedModuleFiles()) liftCombatSettings(file, into, sources, keys);
   }

   /** modules.nbt plus every profile's copy: a profile loaded later must not lose the old modules' choices. */
   private static java.util.List<Path> savedModuleFiles() {
      java.util.List<Path> files = new java.util.ArrayList<>();
      files.add(new File(SpecterCore.FOLDER, "modules.nbt").toPath());
      File[] profiles = new File(SpecterCore.FOLDER, "profiles").listFiles(File::isDirectory);
      if (profiles != null) for (File profile : profiles) files.add(new File(profile, "modules.nbt").toPath());
      return files;
   }

   private static void liftCombatSettings(Path file, String into, String[] sources, Map<String, String> keys) {
      if (!Files.isRegularFile(file)) return;
      try {
         CompoundTag root = NbtIo.read(file);
         if (root == null) return;
         ListTag modules = root.getListOrEmpty("modules");
         for (int i = 0; i < modules.size(); i++) {
            if (modules.getCompoundOrEmpty(i).getStringOr("name", "").equals(into)) return;
         }
         Map<String, CompoundTag> found = new java.util.LinkedHashMap<>();
         for (String name : sources) {
            for (int i = 0; i < modules.size(); i++) {
               CompoundTag module = modules.getCompoundOrEmpty(i);
               if (!module.getStringOr("name", "").equals(name)) continue;
               for (Tag g : module.getCompoundOrEmpty("settings").getListOrEmpty("groups")) {
                  if (!(g instanceof CompoundTag group)) continue;
                  for (Tag s : group.getListOrEmpty("settings")) {
                     if (!(s instanceof CompoundTag setting)) continue;
                     String key = keys.get(setting.getStringOr("name", ""));
                     if (key == null) continue;
                     CompoundTag old = found.get(key);
                     if (old == null || (key.equals("debug") && setting.getBooleanOr("value", false))) found.put(key, setting.copy());
                  }
               }
            }
         }
         if (found.isEmpty()) return;
         Files.copy(file, file.resolveSibling("modules.nbt.before-combat-lift.bak"), StandardCopyOption.REPLACE_EXISTING);
         CompoundTag target = new CompoundTag();
         target.putString("name", into);
         target.putBoolean("active", false);
         ListTag copied = new ListTag();
         for (Map.Entry<String, CompoundTag> e : found.entrySet()) {
            e.getValue().putString("name", e.getKey());
            copied.add(e.getValue());
         }
         CompoundTag holder = new CompoundTag();
         holder.putString("name", "General");
         holder.put("settings", copied);
         ListTag groups = new ListTag();
         groups.add(holder);
         CompoundTag targetSettings = new CompoundTag();
         targetSettings.put("groups", groups);
         target.put("settings", targetSettings);
         modules.add(target);
         NbtIo.write(root, file);
         LOG.info("Combat settings of {} modules were lifted into {} ({})", found.size(), into, file);
      } catch (Exception e) {
         LOG.warn("Could not lift combat settings: {}", e.toString());
      }
   }

   private static void mergeSavedModule(String from, String into, Map<String, String> keys, boolean carryActive) {
      for (Path file : savedModuleFiles()) mergeSavedModule(file, from, into, keys, carryActive);
   }

   private static void mergeSavedModule(Path file, String from, String into, Map<String, String> keys, boolean carryActive) {
      if (!Files.isRegularFile(file)) return;
      try {
         CompoundTag root = NbtIo.read(file);
         if (root == null) return;
         ListTag modules = root.getListOrEmpty("modules");
         int fromIndex = -1, intoIndex = -1;
         for (int i = 0; i < modules.size(); i++) {
            String name = modules.getCompoundOrEmpty(i).getStringOr("name", "");
            if (name.equals(from)) fromIndex = i;
            else if (name.equals(into)) intoIndex = i;
         }
         if (fromIndex < 0) return;

         Files.copy(file, file.resolveSibling("modules.nbt.before-" + from + "-merge.bak"), StandardCopyOption.REPLACE_EXISTING);
         CompoundTag source = modules.getCompoundOrEmpty(fromIndex);
         CompoundTag target;
         if (intoIndex >= 0) {
            target = modules.getCompoundOrEmpty(intoIndex);
         } else {
            target = new CompoundTag();
            target.putString("name", into);
            target.putBoolean("active", false);
            modules.add(target);
         }
         boolean sourceOn = source.getBooleanOr("active", false);
         if (carryActive && sourceOn) target.putBoolean("active", true);

         // Settings.fromTag finds a setting by name in any group, so one holder group is enough
         CompoundTag targetSettings = target.getCompoundOrEmpty("settings");
         ListTag groups = targetSettings.getListOrEmpty("groups");
         CompoundTag holder = new CompoundTag();
         holder.putString("name", "General");
         ListTag copied = new ListTag();
         for (Tag g : source.getCompoundOrEmpty("settings").getListOrEmpty("groups")) {
            if (!(g instanceof CompoundTag group)) continue;
            for (Tag s : group.getListOrEmpty("settings")) {
               if (!(s instanceof CompoundTag setting)) continue;
               String renamed = keys.get(setting.getStringOr("name", ""));
               if (renamed == null) continue;
               CompoundTag copy = setting.copy();
               copy.putString("name", renamed);
               copied.add(copy);
            }
         }
         // A Trader ESP that was switched on and never configured used the defaults (both on): keep that meaning
         if (from.equals("trader-esp") && source.getBooleanOr("active", false)) {
            for (String key : new String[] {"wandering-traders", "llamas"}) {
               boolean saved = false;
               for (Tag c : copied) if (c instanceof CompoundTag ct && ct.getStringOr("name", "").equals(key)) saved = true;
               if (!saved) {
                  CompoundTag on = new CompoundTag();
                  on.putString("name", key);
                  on.putBoolean("value", true);
                  copied.add(on);
               }
            }
         }
         if (!copied.isEmpty()) {
            holder.put("settings", copied);
            groups.add(holder);
            targetSettings.put("groups", groups);
            target.put("settings", targetSettings);
         }

         // the retired module is rebuilt without its entry
         for (int i = modules.size() - 1; i >= 0; i--) {
            if (modules.getCompoundOrEmpty(i).getStringOr("name", "").equals(from)) modules.remove(i);
         }
         NbtIo.write(root, file);
         LOG.info("Saved settings of {} were merged into {} ({})", from, into, file);
      } catch (RuntimeException | IOException e) {
         LOG.warn("Could not merge the saved settings of {} into {}", new Object[]{from, into, e});
      }
   }

   private static void renameSavedModule(String from, String to) {
      for (Path file : savedModuleFiles()) renameSavedModule(file, from, to);
   }

   /**
    * Splits a merged module back into its parts: every part gets all saved settings of {@code from} (renamed per part,
    * keys a part does not have are ignored when it loads), its keybind and favourite, and is on when {@code from} was on
    * and the part's own switch ({@code toggles[i]}, default on) was not off. An entry a part already had is replaced
    * (the merged one is newer). Keeps a .bak; does nothing once {@code from} is gone, so it is safe on every start.
    */
   @SuppressWarnings("unchecked")
   static void splitSavedModule(String from, String[] parts, String[] toggles, Map<String, String>[] renames) {
      for (Path file : savedModuleFiles()) splitSavedModule(file, from, parts, toggles, renames);
   }

   @SuppressWarnings("unchecked")
   static void splitSavedModule(Path file, String from, String[] parts, String[] toggles, Map<String, String>[] renames) {
      if (!Files.isRegularFile(file)) return;
      try {
         CompoundTag root = NbtIo.read(file);
         if (root == null) return;
         ListTag modules = root.getListOrEmpty("modules");
         CompoundTag source = null;
         for (int i = 0; i < modules.size(); i++) {
            if (modules.getCompoundOrEmpty(i).getStringOr("name", "").equals(from)) source = modules.getCompoundOrEmpty(i);
         }
         if (source == null) return;
         Files.copy(file, file.resolveSibling("modules.nbt.before-" + from + "-split.bak"), StandardCopyOption.REPLACE_EXISTING);

         java.util.List<CompoundTag> saved = new java.util.ArrayList<>();
         for (Tag g : source.getCompoundOrEmpty("settings").getListOrEmpty("groups")) {
            if (!(g instanceof CompoundTag group)) continue;
            for (Tag s : group.getListOrEmpty("settings")) if (s instanceof CompoundTag setting) saved.add(setting);
         }
         java.util.Set<String> toggleKeys = java.util.Set.of(toggles);
         boolean wasOn = source.getBooleanOr("active", false);
         java.util.List<CompoundTag> built = new java.util.ArrayList<>();
         for (int p = 0; p < parts.length; p++) {
            boolean partOn = true;
            for (CompoundTag s : saved) if (s.getStringOr("name", "").equals(toggles[p])) partOn = s.getBooleanOr("value", true);
            CompoundTag part = new CompoundTag();
            part.putString("name", parts[p]);
            part.putBoolean("active", wasOn && partOn);
            if (partOn && source.contains("keybind")) part.put("keybind", source.getCompoundOrEmpty("keybind").copy());
            part.putBoolean("toggleOnKeyRelease", source.getBooleanOr("toggleOnKeyRelease", false));
            part.putBoolean("chatFeedback", source.getBooleanOr("chatFeedback", true));
            part.putBoolean("favorite", source.getBooleanOr("favorite", false));
            ListTag copied = new ListTag();
            for (CompoundTag s : saved) {
               String key = s.getStringOr("name", "");
               if (toggleKeys.contains(key)) continue;
               CompoundTag copy = s.copy();
               copy.putString("name", renames[p].getOrDefault(key, key));
               copied.add(copy);
            }
            CompoundTag holder = new CompoundTag();
            holder.putString("name", "General");
            holder.put("settings", copied);
            ListTag groups = new ListTag();
            groups.add(holder);
            CompoundTag settings = new CompoundTag();
            settings.put("groups", groups);
            part.put("settings", settings);
            built.add(part);
         }
         java.util.Set<String> replaced = new java.util.HashSet<>(java.util.Arrays.asList(parts));
         replaced.add(from);
         for (int i = modules.size() - 1; i >= 0; i--) {
            if (replaced.contains(modules.getCompoundOrEmpty(i).getStringOr("name", ""))) modules.remove(i);
         }
         modules.addAll(built);
         NbtIo.write(root, file);
         LOG.info("Saved settings of {} were split into {} ({})", new Object[]{from, String.join(", ", parts), file});
      } catch (RuntimeException | IOException e) {
         LOG.warn("Could not split the saved settings of {}", from, e);
      }
   }

   static void renameSavedModule(Path file, String from, String to) {
      if (Files.isRegularFile(file)) {
         try {
            CompoundTag root = NbtIo.read(file);
            if (root == null) {
               return;
            }

            ListTag modules = root.getListOrEmpty("modules");
            int fromIndex = -1;
            int toIndex = -1;

            for (int i = 0; i < modules.size(); i++) {
               String name = modules.getCompoundOrEmpty(i).getStringOr("name", "");
               if (name.equals(from)) {
                  fromIndex = i;
               } else if (name.equals(to)) {
                  toIndex = i;
               }
            }

            if (fromIndex < 0) {
               return;
            }

            Files.copy(file, file.resolveSibling("modules.nbt.before-" + to + "-rename.bak"), StandardCopyOption.REPLACE_EXISTING);
            modules.getCompoundOrEmpty(fromIndex).putString("name", to);
            if (toIndex >= 0) {
               modules.remove(toIndex);
            }

            NbtIo.write(root, file);
            LOG.info("Saved settings of {} now belong to {} ({})", new Object[]{from, to, file});
         } catch (RuntimeException | IOException var9) {
            LOG.warn("Could not hand the saved settings of {} to {}", new Object[]{from, to, var9});
         }
      }
   }

   public static void registerCategories() {
      Modules.registerCategory(BASES);
      Modules.registerCategory(ESP);
      Modules.registerCategory(DONUT);
      Modules.registerCategory(HUD);
      Modules.registerCategory(TOOLS);
      Modules.registerCategory(PVP);
      Modules.registerCategory(VISUALS);
      Modules.registerCategory(BLATANT);
   }
}
