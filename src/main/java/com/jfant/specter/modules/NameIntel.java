package com.jfant.specter.modules;

import com.jfant.specter.Scope;
import com.jfant.specter.SpecterClientAddon;
import com.jfant.specter.core.SpecterCore;
import com.jfant.specter.core.events.game.GameLeftEvent;
import com.jfant.specter.core.events.render.Render2DEvent;
import com.jfant.specter.core.renderer.text.TextRenderer;
import com.jfant.specter.core.settings.BoolSetting;
import com.jfant.specter.core.settings.IntSetting;
import com.jfant.specter.core.settings.Setting;
import com.jfant.specter.core.settings.SettingGroup;
import com.jfant.specter.core.systems.modules.Module;
import com.jfant.specter.core.utils.render.NametagUtils;
import com.jfant.specter.core.utils.render.color.Color;
import com.jfant.specter.names.OwnerNames;
import com.jfant.specter.render.EntityIndex;
import com.jfant.specter.reveal.PacketTap;
import com.mojang.serialization.DataResult;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.BlockEntityTypes;
import org.joml.Vector3d;

/**
 * Name Intel: every name the server shows you in a place. Text on signs, custom names on banners, the names of player
 * heads, and the owner behind a tamed pet (the owner id is turned into a name through the tab list). The server sends
 * sign, banner and skull data inside the chunk's block-entity list out to about 22 chunks, far past what you can see,
 * so a name can turn up long before you are near it. An information list and a label ESP: it never touches the server.
 * Open the list with <code>.name-intel</code>.
 */
public class NameIntel extends Module {
   public enum Kind {
      SIGN("sign"),
      BANNER("banner"),
      HEAD("head"),
      PET("pet");

      public final String title;

      Kind(String title) {
         this.title = title;
      }
   }

   /** What was read where. {@code owner} is an id (pets) or null; {@code text} is what the block shows. */
   public record Entry(Kind kind, int x, int y, int z, String text, String owner) {
      public String shownText() {
         if (this.owner == null) return this.text;
         String name = OwnerNames.label(this.owner);
         return this.text.isEmpty() ? "owner: " + name : this.text + " (owner: " + name + ")";
      }
   }

   private static final int MAX_ENTRIES = 5000;
   private static final Color LABEL_KIND = new Color(255, 200, 90, 255);
   private static final Color LABEL_TEXT = new Color(255, 255, 255, 255);

   private final SettingGroup sgSources = this.settings.createGroup("Sources");
   private final SettingGroup sgLook = this.settings.createGroup("Look");
   private final SettingGroup sgMemory = this.settings.createGroup("Memory");
   private final Setting<Boolean> signs = this.sgSources
      .add(new BoolSetting.Builder().name("signs").description("Text on signs and hanging signs, front and back.").defaultValue(true).build());
   private final Setting<Boolean> banners = this.sgSources
      .add(new BoolSetting.Builder().name("banners").description("Custom names on banners.").defaultValue(true).build());
   private final Setting<Boolean> heads = this.sgSources
      .add(new BoolSetting.Builder().name("heads").description("Player heads and skulls that carry a name.").defaultValue(true).build());
   private final Setting<Boolean> pets = this.sgSources
      .add(new BoolSetting.Builder().name("pet-owners").description("Who owns the tamed pets you see (wolves, cats, horses, parrots...).").defaultValue(true).build());
   private final Setting<Boolean> labels = this.sgLook
      .add(new BoolSetting.Builder().name("labels").description("Write what was found over its place in the world.").defaultValue(true).build());
   private final Setting<Integer> labelDistance = this.sgLook
      .add(
         new IntSetting.Builder()
            .name("label-distance")
            .description("Only label places this many blocks away or closer.")
            .defaultValue(64)
            .range(8, 512)
            .sliderRange(16, 256)
            .visible(this.labels::get)
            .build()
      );
   private final Setting<Integer> maxLabels = this.sgLook
      .add(
         new IntSetting.Builder()
            .name("max-labels")
            .description("At most this many labels at once, nearest first.")
            .defaultValue(24)
            .range(1, 100)
            .sliderRange(4, 60)
            .visible(this.labels::get)
            .build()
      );
   private final Setting<Boolean> remember = this.sgMemory
      .add(new BoolSetting.Builder().name("remember").description("Save what was found per server and dimension and reload it when you come back.").defaultValue(true).build());

   private final Map<String, Entry> entries = new ConcurrentHashMap<>();
   private final Consumer<Packet<?>> sink = this::take;
   private final Vector3d labelPos = new Vector3d();
   private String scope;
   private int ticks;
   private volatile boolean dirty;

   public NameIntel() {
      super(SpecterClientAddon.BASES, "name-intel", "Lists the names the server shows you: sign text, banner and head names, and who owns the pets around. Reads chunk data far past your view distance. Sends nothing.");
   }

   public List<Entry> all() {
      List<Entry> out = new ArrayList<>(this.entries.values());
      if (this.mc.player != null) {
         double px = this.mc.player.getX(), pz = this.mc.player.getZ();
         out.sort(Comparator.comparingDouble(e -> (e.x - px) * (e.x - px) + (e.z - pz) * (e.z - pz)));
      }
      return out;
   }

   public List<Entry> search(String text) {
      String needle = text.toLowerCase(Locale.ROOT);
      List<Entry> out = new ArrayList<>();
      for (Entry e : this.all()) {
         if (e.shownText().toLowerCase(Locale.ROOT).contains(needle)) out.add(e);
      }
      return out;
   }

   public void clear() {
      this.entries.clear();
      this.dirty = true;
   }

   public static NameIntel get() {
      return com.jfant.specter.core.systems.modules.Modules.get().get(NameIntel.class);
   }

   @Override
   public void onActivate() {
      this.scope = null;
      this.entries.clear();
      PacketTap.add(this.sink);
   }

   @Override
   public void onDeactivate() {
      PacketTap.remove(this.sink);
      this.saveIfRemembering();
      this.scope = null;
   }

   @Override
   public String getInfoString() {
      return this.entries.isEmpty() ? null : Integer.toString(this.entries.size());
   }

   @EventHandler
   private void onGameLeft(GameLeftEvent event) {
      this.saveIfRemembering();
      this.entries.clear();
      this.scope = null;
   }

   // ---- reading (network thread) ----

   private void take(Packet<?> packet) {
      if (packet instanceof ClientboundLevelChunkWithLightPacket data) {
         data.chunkData().forEachBlockEntityTag(data.x(), data.z(), (pos, type, nbt) -> this.read(pos, type, nbt));
      } else if (packet instanceof ClientboundBlockEntityDataPacket update) {
         this.read(update.getPos(), update.getType(), update.getTag());
      }
   }

   private void read(BlockPos pos, BlockEntityType<?> type, CompoundTag nbt) {
      if (nbt == null) return;
      if ((type == BlockEntityTypes.SIGN || type == BlockEntityTypes.HANGING_SIGN) && this.signs.get()) {
         String front = sideText(nbt.getCompoundOrEmpty("front_text"));
         String back = sideText(nbt.getCompoundOrEmpty("back_text"));
         String text = front.isEmpty() ? back : back.isEmpty() ? front : front + " | " + back;
         this.put(Kind.SIGN, pos, text, null);
      } else if (type == BlockEntityTypes.BANNER && this.banners.get()) {
         this.put(Kind.BANNER, pos, componentText(nbt.get("CustomName")), null);
      } else if (type == BlockEntityTypes.SKULL && this.heads.get()) {
         String name = componentText(nbt.get("custom_name"));
         String profile = profileName(nbt.get("profile"));
         this.put(Kind.HEAD, pos, !name.isEmpty() ? name : profile, null);
      }
   }

   private void put(Kind kind, BlockPos pos, String text, String owner) {
      text = text == null ? "" : text.strip();
      String key = kind.name() + ":" + pos.asLong();
      if (text.isEmpty() && owner == null) {
         if (this.entries.remove(key) != null) this.dirty = true;
         return;
      }
      if (this.entries.size() >= MAX_ENTRIES && !this.entries.containsKey(key)) return;
      Entry entry = new Entry(kind, pos.getX(), pos.getY(), pos.getZ(), text, owner);
      if (!entry.equals(this.entries.put(key, entry))) this.dirty = true;
   }

   private static String sideText(CompoundTag side) {
      Tag messages = side.get("messages");
      if (!(messages instanceof ListTag list)) return "";
      StringBuilder out = new StringBuilder();
      for (Tag line : list) {
         String s = componentText(line);
         if (s.isEmpty()) continue;
         if (out.length() > 0) out.append(' ');
         out.append(s);
      }
      return out.toString();
   }

   /** The plain text of a text component stored as NBT (what chunk data holds), "" when it cannot be read. */
   static String componentText(Tag tag) {
      if (tag == null) return "";
      try {
         DataResult<Component> parsed = ComponentSerialization.CODEC.parse(NbtOps.INSTANCE, tag);
         Component c = parsed.result().orElse(null);
         if (c != null) return c.getString().strip();
      } catch (RuntimeException ignored) {
         // fall through to the raw reading
      }
      return tag instanceof StringTag s ? s.value().strip() : "";
   }

   /** Name from a skull's profile: either a bare name, or a compound with a name and/or an id. */
   private static String profileName(Tag profile) {
      if (profile == null) return "";
      if (profile instanceof StringTag s) return s.value();
      if (profile instanceof CompoundTag c) {
         String name = c.getStringOr("name", "");
         if (!name.isEmpty()) return name;
         int[] id = c.getIntArray("id").orElse(null);
         if (id != null && id.length == 4) {
            UUID uuid = new UUID((long)id[0] << 32 | id[1] & 0xFFFFFFFFL, (long)id[2] << 32 | id[3] & 0xFFFFFFFFL);
            String known = OwnerNames.name(uuid.toString());
            return known != null ? known : "";
         }
      }
      return "";
   }

   // ---- pets (client thread) ----

   @EventHandler
   private void onTick(com.jfant.specter.core.events.world.TickEvent.Post event) {
      if (this.mc.level == null || this.mc.player == null) return;
      String current = Scope.current(this.mc);
      if (!current.equals(this.scope)) {
         this.saveIfRemembering();
         this.scope = current;
         this.loadIfRemembering();
      }

      this.ticks++;
      if (this.pets.get() && this.ticks % 20 == 0) {
         for (OwnableEntity pet : EntityIndex.pets(this.mc)) {
            UUID owner = pet.getOwnerReference() == null ? null : pet.getOwnerReference().getUUID();
            if (owner != null && pet instanceof Entity entity && !entity.isRemoved()) {
               this.put(Kind.PET, entity.blockPosition(), entity.getType().getDescription().getString(), owner.toString());
            }
         }
      }

      if (this.remember.get() && this.dirty && this.ticks % 600 == 0) this.saveIfRemembering();
   }

   // ---- labels ----

   @EventHandler
   private void onRender2D(Render2DEvent event) {
      if (!this.labels.get() || this.mc.player == null || this.entries.isEmpty()) return;
      double maxSq = (double)this.labelDistance.get() * this.labelDistance.get();
      List<Entry> near = new ArrayList<>();
      for (Entry e : this.entries.values()) {
         if (this.mc.player.distanceToSqr(e.x + 0.5, e.y + 0.5, e.z + 0.5) <= maxSq) near.add(e);
      }
      near.sort(Comparator.comparingDouble(e -> this.mc.player.distanceToSqr(e.x + 0.5, e.y + 0.5, e.z + 0.5)));
      TextRenderer text = TextRenderer.get();
      int shown = 0;
      for (Entry e : near) {
         if (shown >= this.maxLabels.get()) break;
         this.labelPos.set(e.x + 0.5, e.y + 1.0, e.z + 0.5);
         if (!NametagUtils.to2D(this.labelPos, 1.0)) continue;
         shown++;
         String body = e.shownText();
         if (body.length() > 60) body = body.substring(0, 57) + "...";
         NametagUtils.begin(this.labelPos, event.graphics);
         text.begin(event.graphics);
         double h = text.getHeight(true);
         text.render(body, -text.getWidth(body, true) / 2.0, -h * 2, LABEL_TEXT, true);
         text.render(e.kind.title, -text.getWidth(e.kind.title, true) / 2.0, -h, LABEL_KIND, true);
         text.end();
         NametagUtils.end(event.graphics);
      }
   }

   // ---- memory ----

   private File file() {
      return this.scope == null ? null : new File(new File(new File(SpecterCore.FOLDER, "specter"), "names"), this.scope + ".csv");
   }

   private void saveIfRemembering() {
      File file = this.file();
      if (!this.remember.get() || file == null || this.entries.isEmpty()) return;
      try {
         Files.createDirectories(file.getParentFile().toPath());
         try (BufferedWriter w = Files.newBufferedWriter(file.toPath(), StandardCharsets.UTF_8)) {
            for (Entry e : this.entries.values()) {
               w.write(e.kind.name() + "\t" + e.x + "\t" + e.y + "\t" + e.z + "\t" + clean(e.text) + "\t" + (e.owner == null ? "" : e.owner));
               w.newLine();
            }
         }
         this.dirty = false;
      } catch (IOException ex) {
         SpecterClientAddon.LOG.warn("Name Intel: could not save {}", file, ex);
      }
   }

   private void loadIfRemembering() {
      File file = this.file();
      if (!this.remember.get() || file == null || !file.isFile()) return;
      try (BufferedReader r = Files.newBufferedReader(file.toPath(), StandardCharsets.UTF_8)) {
         String line;
         while ((line = r.readLine()) != null && this.entries.size() < MAX_ENTRIES) {
            String[] p = line.split("\t", -1);
            if (p.length < 6) continue;
            Kind kind = Kind.valueOf(p[0]);
            BlockPos pos = new BlockPos(Integer.parseInt(p[1]), Integer.parseInt(p[2]), Integer.parseInt(p[3]));
            this.entries.putIfAbsent(kind.name() + ":" + pos.asLong(), new Entry(kind, pos.getX(), pos.getY(), pos.getZ(), p[4], p[5].isEmpty() ? null : p[5]));
         }
      } catch (IOException | RuntimeException ex) {
         SpecterClientAddon.LOG.warn("Name Intel: could not read {}", file, ex);
      }
   }

   private static String clean(String s) {
      return s.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ');
   }
}
