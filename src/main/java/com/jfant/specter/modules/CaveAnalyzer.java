package com.jfant.specter.modules;

import com.jfant.specter.SpecterClientAddon;
import com.jfant.specter.cave.CaveAnalysis;
import com.jfant.specter.cave.CaveMemory;
import com.jfant.specter.cave.SeedCaves;
import com.jfant.specter.core.events.render.Render2DEvent;
import com.jfant.specter.core.events.render.Render3DEvent;
import com.jfant.specter.core.events.world.BlockUpdateEvent;
import com.jfant.specter.core.events.world.ChunkDataEvent;
import com.jfant.specter.core.events.world.TickEvent;
import com.jfant.specter.core.renderer.ShapeMode;
import com.jfant.specter.core.renderer.text.TextRenderer;
import com.jfant.specter.core.settings.BoolSetting;
import com.jfant.specter.core.settings.ColorSetting;
import com.jfant.specter.core.settings.EnumSetting;
import com.jfant.specter.core.settings.IntSetting;
import com.jfant.specter.core.settings.Setting;
import com.jfant.specter.core.settings.SettingGroup;
import com.jfant.specter.core.settings.StringSetting;
import com.jfant.specter.core.systems.modules.Module;
import com.jfant.specter.core.utils.render.NametagUtils;
import com.jfant.specter.core.utils.render.color.Color;
import com.jfant.specter.core.utils.render.color.SettingColor;
import com.jfant.specter.notify.Alerts;
import com.jfant.specter.render.EspStyle;
import com.jfant.specter.webhook.Webhook;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.List;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.joml.Vector3d;

/**
 * Marks caves: the ones in chunks you have loaded (from the real blocks), and, from the world seed, the natural noise
 * caves around you that you have not loaded yet, with their entrances. Big seed caves are announced with distance and
 * direction. Optional: loaded spots where the seed says solid stone but the world has a narrow gap (likely dug).
 */
public class CaveAnalyzer extends Module {
   private static final long SUMMARY_EVERY_MS = 30000L;
   /** DonutSMP's overworld seed (verified). */
   public static final String DONUT_SEED = "6608149111735331168";
   /** At most one seed-cave alert per this long, so flying around does not spam. */
   private static final long PING_COOLDOWN_MS = 60000L;
   /** No second alert for a cave whose marker is within this many chunks of one already announced (markers drift as more is sampled). */
   private static final int PING_AREA_CHUNKS = 8;
   private static final int MAX_DUG = 400;
   private static final Color LABEL_TEXT = new Color(235, 235, 235);

   private final SettingGroup sgGeneral = this.settings.createGroup("Detection");
   private final SettingGroup sgAlerts = this.settings.createGroup("Alerts");
   private final SettingGroup sgRender = this.settings.createGroup("Render");
   private final SettingGroup sgAdvanced = this.settings.createGroup("Advanced", false);
   private final Setting<Integer> range = this.sgGeneral
      .add(
         new IntSetting.Builder()
            .name("range")
            .description("How many chunks around you to look at in the loaded world, counting chunks remembered from earlier this session.")
            .defaultValue(16)
            .range(4, 32)
            .sliderRange(4, 32)
            .build()
      );
   private final Setting<Boolean> seedCaves = this.sgGeneral
      .add(
         new BoolSetting.Builder()
            .name("seed-caves")
            .description("Predict the natural caves around you from the world seed, also in chunks you have not loaded. Overworld only.")
            .defaultValue(true)
            .build()
      );
   private final Setting<String> seed = this.sgGeneral
      .add(
         new StringSetting.Builder()
            .name("seed")
            .description("The world seed. Starts as DonutSMP's; type another number (or text, like the vanilla world screen) for another server.")
            .defaultValue(DONUT_SEED)
            .visible(this.seedCaves::get)
            .build()
      );
   private final Setting<Integer> seedRange = this.sgGeneral
      .add(
         new IntSetting.Builder()
            .name("seed-range")
            .description("How many chunks around you the seed prediction covers.")
            .defaultValue(10)
            .range(2, 24)
            .sliderRange(2, 24)
            .visible(this.seedCaves::get)
            .build()
      );
   private final Setting<Boolean> dugCheck = this.sgGeneral
      .add(
         new BoolSetting.Builder()
            .name("dug-check")
            .description("In loaded chunks, mark narrow gaps where the seed says deep solid stone: likely dug by a player. Old-style carver caves can also show up.")
            .defaultValue(false)
            .visible(this.seedCaves::get)
            .build()
      );
   private final Setting<Integer> minY = this.sgAdvanced
      .add(new IntSetting.Builder().name("min-y").description("The lowest height looked at.").defaultValue(-64).range(-64, 320).sliderRange(-64, 128).build());
   private final Setting<Integer> maxY = this.sgAdvanced
      .add(
         new IntSetting.Builder()
            .name("max-y")
            .description("The highest height looked at. Open blocks above the ground never count as a cave, whatever this is.")
            .defaultValue(128)
            .range(-64, 320)
            .sliderRange(-64, 320)
            .build()
      );
   private final Setting<Integer> minCave = this.sgAdvanced
      .add(
         new IntSetting.Builder()
            .name("min-cave-size")
            .description("The fewest open blocks a loaded pocket needs to count as a cave.")
            .defaultValue(500)
            .range(500, 5000)
            .sliderRange(500, 5000)
            .build()
      );
   private final Setting<Integer> seedMinSize = this.sgAdvanced
      .add(
         new IntSetting.Builder()
            .name("seed-min-size")
            .description("The fewest blocks (estimated) a seed cave needs to be marked. Large and Colossal ones are announced.")
            .defaultValue(5000)
            .range(1000, 100000)
            .sliderRange(1000, 50000)
            .visible(this.seedCaves::get)
            .build()
      );
   private final Setting<Integer> maxCaves = this.sgAdvanced
      .add(
         new IntSetting.Builder()
            .name("max-caves")
            .description("How many of the nearest caves to mark (loaded and seed caves each).")
            .defaultValue(7)
            .range(0, 30)
            .sliderRange(0, 15)
            .build()
      );
   private final Setting<CaveAnalyzer.PingSize> pingSize = this.sgAdvanced
      .add(
         new EnumSetting.Builder<CaveAnalyzer.PingSize>()
            .name("ping-size")
            .description("The smallest seed cave that gets an alert (all Large and Colossal ones are marked in the world either way). One alert a minute at most.")
            .defaultValue(CaveAnalyzer.PingSize.Colossal)
            .visible(this.seedCaves::get)
            .build()
      );
   private final Setting<Boolean> entrances = this.sgAdvanced
      .add(
         new BoolSetting.Builder()
            .name("entrances")
            .description("Mark where a seed cave opens to the sky.")
            .defaultValue(true)
            .visible(this.seedCaves::get)
            .build()
      );
   // Announces big seed caves (loaded caves are too common to announce)
   private final Alerts alerts = new Alerts(this, this.sgAlerts, this.sgAdvanced, "Cave Analyzer", false, Alerts.Mode.Toast, false);
   private final Setting<SettingColor> caveColor = this.sgRender
      .add(
         new ColorSetting.Builder()
            .name("cave-color")
            .description("The colour of loaded cave markers, beams and labels.")
            .defaultValue(new SettingColor(120, 210, 255, 60))
            .build()
      );
   private final Setting<SettingColor> seedColor = this.sgRender
      .add(
         new ColorSetting.Builder()
            .name("seed-color")
            .description("The colour of seed cave markers, entrances, beams and labels.")
            .defaultValue(new SettingColor(90, 255, 170, 60))
            .visible(this.seedCaves::get)
            .build()
      );
   private final Setting<Boolean> beams = this.sgRender
      .add(new BoolSetting.Builder().name("beams").description("Draw a beam up from each cave marker.").defaultValue(true).build());
   private final Setting<Boolean> labels = this.sgAdvanced
      .add(new BoolSetting.Builder().name("labels").description("Label each cave with its size (seed caves also with distance and direction).").defaultValue(true).build());
   private final Setting<SettingColor> dugColor = this.sgAdvanced
      .add(
         new ColorSetting.Builder()
            .name("dug-color")
            .description("The colour of likely dug spots.")
            .defaultValue(new SettingColor(255, 80, 80, 70))
            .visible(() -> this.seedCaves.get() && this.dugCheck.get())
            .build()
      );
   private final EspStyle espStyle = new EspStyle(this.sgAdvanced);

   private final CaveMemory memory = new CaveMemory("Cave Analyzer");
   private final SeedCaves seedScan = new SeedCaves();
   private List<CaveAnalysis.Cave> caves = List.of();
   private List<SeedCaves.Pocket> pockets = List.of();
   private SeedCaves.Snapshot shown;
   private CaveAnalysis.Result result;
   private String lastSummary = "";
   private long lastSummaryAt;
   private final LongOpenHashSet announced = new LongOpenHashSet();
   private final LongOpenHashSet dug = new LongOpenHashSet();
   private final LongArrayList dugList = new LongArrayList();
   private int dugCursor;
   private long dugSeed;
   private boolean warned;
   private long lastPingAt;
   private final Vector3d labelPos = new Vector3d();
   private final Color line = new Color();
   private final BlockPos.MutableBlockPos probe = new BlockPos.MutableBlockPos();

   public CaveAnalyzer() {
      super(
         SpecterClientAddon.BASES,
         "cave-analyzer",
         "Marks the nearest caves with a beam and their size (Small to Colossal), and predicts the caves around you from the world seed, even where you have not been."
      );
   }

   @Override
   public void onActivate() {
      this.memory.start();
      this.seedScan.start();
      this.caves = List.of();
      this.pockets = List.of();
      this.shown = null;
      this.result = null;
      this.lastSummary = "";
      // announced caves are kept for the session: a server switch re-activates the module and must not re-announce them
      this.clearDug();
      this.warned = false;
   }

   @Override
   public void onDeactivate() {
      // also runs on every server switch (Modules un- and re-subscribes active modules), so it does not say "off"
      SpecterClientAddon.LOG.debug("Cave Analyzer: stopped - {} chunks remembered, {} caves, {} seed caves", new Object[]{this.memory.remembered(), this.caves.size(), this.pockets.size()});
      this.memory.stop();
      this.seedScan.stop();
      this.caves = List.of();
      this.pockets = List.of();
      this.shown = null;
      this.result = null;
      this.clearDug();
   }

   private void clearDug() {
      this.dug.clear();
      this.dugList.clear();
      this.dugCursor = 0;
   }

   @EventHandler
   private void onChunkData(ChunkDataEvent event) {
      if (this.mc.player != null) {
         this.memory.onChunkData(event.chunk(), this.mc.player.getX(), this.mc.player.getZ(), this.range.get());
      }
   }

   @EventHandler
   private void onBlockUpdate(BlockUpdateEvent event) {
      this.memory.onBlockUpdate(event.pos);
   }

   @EventHandler
   private void onTick(TickEvent.Post event) {
      if (!this.isActive()) return; // never work for a stale subscription
      CaveAnalysis.Settings s = new CaveAnalysis.Settings(this.minCave.get(), true, false, 8, false);
      CaveAnalysis.Result r = this.memory.tick(this.mc, this.range.get(), this.minY.get(), this.maxY.get(), s);
      if (r != null) {
         this.result = r;
         this.caves = r.caves();
         int[] counts = r.sizeCounts();
         String summary = r.caves().size() + " caves in range (colossal " + counts[3] + ", large " + counts[2] + ", medium " + counts[1] + ", small " + counts[0] + ")";
         long now = System.currentTimeMillis();
         if (!summary.equals(this.lastSummary) && now - this.lastSummaryAt >= SUMMARY_EVERY_MS) {
            this.lastSummary = summary;
            this.lastSummaryAt = now;
            SpecterClientAddon.LOG.info("Cave Analyzer: {}, {} chunks looked at ({} remembered), {} ms", new Object[]{summary, r.chunks(), this.memory.remembered(), r.millis()});
            // where the real Large / Colossal caves are, so the seed prediction can be checked against the log
            StringBuilder big = new StringBuilder();
            for (CaveAnalysis.Cave cave : r.caves()) {
               if (cave.size() >= 2) big.append(big.length() == 0 ? "" : "; ").append(CaveAnalysis.SIZES[cave.size()]).append(' ').append(cave.x()).append(' ').append(cave.y()).append(' ').append(cave.z());
            }
            if (big.length() > 0) SpecterClientAddon.LOG.info("Cave Analyzer: real big caves: {}", big);
         }
      }
      this.seedTick();
   }

   private boolean seedActive() {
      return this.seedCaves.get() && this.mc.player != null && this.mc.level != null && this.mc.level.dimension() == Level.OVERWORLD;
   }

   private void seedTick() {
      if (!this.seedActive()) {
         this.pockets = List.of();
         this.shown = null;
         return;
      }
      long seedValue = SeedCaves.parseSeed(this.seed.get());
      ChunkPos at = this.mc.player.chunkPosition();
      this.seedScan.look(seedValue, at.x(), at.z(), this.seedRange.get(), this.minY.get(), this.maxY.get(), this.seedMinSize.get());
      Throwable failure = this.seedScan.failure();
      if (failure != null && !this.warned) {
         this.warned = true;
         SpecterClientAddon.LOG.warn("Cave Analyzer: the seed prediction failed", failure);
         this.error("The seed prediction failed: %s", failure.toString());
      }
      SeedCaves.Snapshot snap = this.seedScan.snapshot();
      if (snap != null && snap != this.shown && snap.seed() == seedValue) {
         this.shown = snap;
         this.pockets = snap.pockets();
         this.ping(snap.pockets());
      }
      if (this.dugCheck.get()) this.dugTick(seedValue);
   }

   /** Announces the nearest new seed cave of ping-size or bigger: one at a time, a minute apart, never twice for one area. */
   private void ping(List<SeedCaves.Pocket> list) {
      long now = System.currentTimeMillis();
      if (now - this.lastPingAt < PING_COOLDOWN_MS) return;
      int minSize = this.pingSize.get() == CaveAnalyzer.PingSize.Large ? 2 : 3;
      for (SeedCaves.Pocket p : list) {
         if (p.size() < minSize) continue;
         int cx = p.x() >> 4, cz = p.z() >> 4;
         boolean near = false;
         for (int dx = -PING_AREA_CHUNKS; dx <= PING_AREA_CHUNKS && !near; dx++) {
            for (int dz = -PING_AREA_CHUNKS; dz <= PING_AREA_CHUNKS; dz++) {
               if (this.announced.contains(ChunkPos.pack(cx + dx, cz + dz))) {
                  near = true;
                  break;
               }
            }
         }
         if (near) continue;
         this.announced.add(ChunkPos.pack(cx, cz));
         this.lastPingAt = now;
         String title = CaveAnalysis.SIZES[p.size()] + " Cave (seed)";
         String text = this.where(p) + " at " + p.x() + ", " + p.y() + ", " + p.z()
            + (p.entrance() ? ", entrance at " + p.ex() + ", " + p.ey() + ", " + p.ez() : ", no entrance");
         SpecterClientAddon.LOG.debug("Cave Analyzer: {} - {} (~{} blocks)", new Object[]{title, text, p.blocks()});
         this.alerts.send(new ItemStack(Items.SPYGLASS), title, text);
         this.alerts.webhook(new Webhook.Embed(title, text, Webhook.ORANGE).context());
         return;
      }
   }

   /** "84 m NE" from the player. */
   private String where(SeedCaves.Pocket p) {
      double dx = p.x() + 0.5 - this.mc.player.getX(), dz = p.z() + 0.5 - this.mc.player.getZ();
      return (int)Math.sqrt(dx * dx + dz * dz) + " m " + compass(dx, dz);
   }

   private static String compass(double dx, double dz) {
      int i = (int)Math.round(Math.toDegrees(Math.atan2(dx, -dz)) / 45.0) & 7;
      return new String[]{"N", "NE", "E", "SE", "S", "SW", "W", "NW"}[i];
   }

   /**
    * Looks at a few loaded chunks per tick: at every sampled point where the seed says solid stone with stone above,
    * an air block in a narrow gap (at most three open sides around it) is a likely dug spot.
    */
   private void dugTick(long seedValue) {
      if (seedValue != this.dugSeed) {
         this.dugSeed = seedValue;
         this.clearDug();
      }
      int view = Math.min(this.seedRange.get(), this.mc.options.getEffectiveRenderDistance());
      int side = 2 * view + 1;
      ChunkPos at = this.mc.player.chunkPosition();
      for (int n = 0; n < 2; n++) {
         int k = this.dugCursor++ % (side * side);
         int cx = at.x() - view + k % side, cz = at.z() - view + k / side;
         LevelChunk chunk = this.mc.level.getChunkSource().getChunk(cx, cz, false);
         SeedCaves.Grid grid = chunk == null ? null : this.seedScan.grid(cx, cz);
         if (grid == null) continue;
         for (int lx = 0; lx < 16; lx += SeedCaves.STEP) {
            for (int lz = 0; lz < 16; lz += SeedCaves.STEP) {
               for (int y = Math.floorDiv(this.minY.get(), SeedCaves.STEP) * SeedCaves.STEP; y <= this.maxY.get(); y += SeedCaves.STEP) {
                  if (!grid.solidDeep(lx, y, lz, 1)) continue;
                  int x = cx * 16 + lx, z = cz * 16 + lz;
                  long key = BlockPos.asLong(x, y, z);
                  if (!chunk.getBlockState(this.probe.set(x, y, z)).isAir()) {
                     if (this.dug.remove(key)) this.dugList.rem(key);
                     continue;
                  }
                  if (this.dug.contains(key) || this.dugList.size() >= MAX_DUG || !this.narrow(chunk, x, y, z)) continue;
                  this.dug.add(key);
                  this.dugList.add(key);
               }
            }
         }
      }
   }

   private boolean narrow(LevelChunk chunk, int x, int y, int z) {
      int open = 0;
      for (int dx = -1; dx <= 1; dx++) {
         for (int dz = -1; dz <= 1; dz++) {
            if (dx == 0 && dz == 0) continue;
            BlockState s = this.mc.level.getBlockState(this.probe.set(x + dx, y, z + dz));
            if (s.isAir()) open++;
         }
      }
      return open <= 3;
   }

   @EventHandler
   private void onRender3D(Render3DEvent event) {
      if (!this.isActive()) return;
      int limit = this.maxCaves.get();
      int shownCaves = Math.min(limit, this.caves.size());
      if (shownCaves != 0) {
         SettingColor c = this.caveColor.get();
         this.line.set(c.r, c.g, c.b, 255);
         for (int i = 0; i < shownCaves; i++) {
            CaveAnalysis.Cave cave = this.caves.get(i);
            this.espStyle.colours(c, this.line, this.mc.player.distanceToSqr(cave.x() + 0.5, cave.y(), cave.z() + 0.5));
            event.renderer.box(cave.x() + 0.3, cave.y(), cave.z() + 0.3, cave.x() + 0.7, cave.y() + 0.4, cave.z() + 0.7, this.espStyle.side(), this.espStyle.line(), this.espStyle.mode(ShapeMode.Both), 0);
            if (this.beams.get()) {
               event.renderer.line(cave.x() + 0.5, cave.y() + 0.4, cave.z() + 0.5, cave.x() + 0.5, cave.y() + 40, cave.z() + 0.5, this.line);
            }
         }
      }

      int shownSeed = Math.min(limit, this.pockets.size());
      if (shownSeed != 0) {
         SettingColor c = this.seedColor.get();
         this.line.set(c.r, c.g, c.b, 255);
         for (int i = 0; i < shownSeed; i++) {
            SeedCaves.Pocket p = this.pockets.get(i);
            this.espStyle.colours(c, this.line, this.mc.player.distanceToSqr(p.x() + 0.5, p.y(), p.z() + 0.5));
            event.renderer.box(p.x(), p.y(), p.z(), p.x() + 1, p.y() + 1, p.z() + 1, this.espStyle.side(), this.espStyle.line(), this.espStyle.mode(ShapeMode.Both), 0);
            if (this.beams.get()) {
               event.renderer.line(p.x() + 0.5, p.y() + 1, p.z() + 0.5, p.x() + 0.5, p.y() + 60, p.z() + 0.5, this.line);
            }
            if (p.entrance() && this.entrances.get()) {
               event.renderer.box(p.ex() + 0.2, p.ey(), p.ez() + 0.2, p.ex() + 0.8, p.ey() + 0.6, p.ez() + 0.8, this.espStyle.side(), this.espStyle.line(), this.espStyle.mode(ShapeMode.Both), 0);
            }
         }
      }

      if (this.dugCheck.get() && this.seedActive() && !this.dugList.isEmpty()) {
         SettingColor c = this.dugColor.get();
         this.line.set(c.r, c.g, c.b, 255);
         for (int i = 0; i < this.dugList.size(); i++) {
            long key = this.dugList.getLong(i);
            int x = BlockPos.getX(key), y = BlockPos.getY(key), z = BlockPos.getZ(key);
            this.espStyle.colours(c, this.line, this.mc.player.distanceToSqr(x + 0.5, y + 0.5, z + 0.5));
            event.renderer.box(x, y, z, x + 1, y + 1, z + 1, this.espStyle.side(), this.espStyle.line(), this.espStyle.mode(ShapeMode.Both), 0);
         }
      }
   }

   @EventHandler
   private void onRender2D(Render2DEvent event) {
      if (!this.isActive()) return;
      if (!this.labels.get()) return;
      int limit = this.maxCaves.get();
      TextRenderer text = TextRenderer.get();
      int shownCaves = Math.min(limit, this.caves.size());
      if (shownCaves != 0) {
         SettingColor c = this.caveColor.get();
         this.line.set(c.r, c.g, c.b, 255);
         for (int i = 0; i < shownCaves; i++) {
            CaveAnalysis.Cave cave = this.caves.get(i);
            this.labelPos.set(cave.x() + 0.5, cave.y() + 1.2, cave.z() + 0.5);
            if (NametagUtils.to2D(this.labelPos, 1.3)) {
               String name = CaveAnalysis.SIZES[cave.size()] + " Cave";
               NametagUtils.begin(this.labelPos, event.graphics);
               text.begin(event.graphics);
               text.render(name, -text.getWidth(name, true) / 2.0, -text.getHeight(true), this.line, true);
               text.end();
               NametagUtils.end(event.graphics);
            }
         }
      }

      int shownSeed = Math.min(limit, this.pockets.size());
      if (shownSeed != 0) {
         SettingColor c = this.seedColor.get();
         this.line.set(c.r, c.g, c.b, 255);
         for (int i = 0; i < shownSeed; i++) {
            SeedCaves.Pocket p = this.pockets.get(i);
            this.labelPos.set(p.x() + 0.5, p.y() + 1.8, p.z() + 0.5);
            if (NametagUtils.to2D(this.labelPos, 1.3)) {
               String head = CaveAnalysis.SIZES[p.size()] + " Cave (seed)";
               String second = this.where(p) + ", y " + p.y() + (p.entrance() ? "" : ", closed");
               NametagUtils.begin(this.labelPos, event.graphics);
               text.begin(event.graphics);
               double h = text.getHeight(true);
               text.render(head, -text.getWidth(head, true) / 2.0, -h * 2.0, this.line, true);
               text.render(second, -text.getWidth(second, true) / 2.0, -h, LABEL_TEXT, true);
               text.end();
               NametagUtils.end(event.graphics);
            }
            if (p.entrance() && this.entrances.get()) {
               this.labelPos.set(p.ex() + 0.5, p.ey() + 1.2, p.ez() + 0.5);
               if (NametagUtils.to2D(this.labelPos, 1.1)) {
                  NametagUtils.begin(this.labelPos, event.graphics);
                  text.begin(event.graphics);
                  text.render("Entrance", -text.getWidth("Entrance", true) / 2.0, -text.getHeight(true), this.line, true);
                  text.end();
                  NametagUtils.end(event.graphics);
               }
            }
         }
      }
   }

   /** Lines for the .caves command: the nearest seed caves, nearest first. */
   public java.util.List<String> nearestSeedCaves(int max) {
      java.util.List<String> out = new java.util.ArrayList<>();
      if (!this.seedActive()) {
         out.add(this.seedCaves.get() ? "Seed caves work in the Overworld only." : "Seed Caves is off in Cave Analyzer.");
         return out;
      }
      if (this.pockets.isEmpty()) {
         out.add(this.shown == null || this.shown.pending() > 0 ? "Still working out the caves around you..." : "No seed caves above the minimum size in range.");
         return out;
      }
      out.add("Nearest seed caves (seed " + SeedCaves.parseSeed(this.seed.get()) + "):");
      for (int i = 0; i < Math.min(max, this.pockets.size()); i++) {
         SeedCaves.Pocket p = this.pockets.get(i);
         out.add("  " + CaveAnalysis.SIZES[p.size()] + ", " + this.where(p) + ", at " + p.x() + " " + p.y() + " " + p.z()
            + (p.entrance() ? ", entrance " + p.ex() + " " + p.ey() + " " + p.ez() : ", closed"));
      }
      return out;
   }

   public static enum PingSize {
      Large,
      Colossal
   }

   @Override
   public String getInfoString() {
      int n = this.caves.size() + this.pockets.size();
      if (this.shown != null && this.shown.pending() > 0) return n + " (" + this.shown.pending() + " left)";
      return this.result == null && this.shown == null ? null : String.valueOf(n);
   }
}
