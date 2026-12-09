package com.jfant.specter.render;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.animal.equine.Llama;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.wanderingtrader.WanderingTrader;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEnderpearl;

/**
 * One walk over the level's entities per game tick, shared by every module that only cares about a few kinds
 * (Item ESP, Item Nametags, Base ESP villagers, Stasis Finder, Sus Area Analyzer ...). Before this, each of them walked
 * the full entity list every frame. The lists are at most one tick old; always skip {@link Entity#isRemoved()}.
 * Client thread only.
 */
public final class EntityIndex {
   private static final List<ItemEntity> ITEMS = new ArrayList<>();
   private static final List<Villager> VILLAGERS = new ArrayList<>();
   private static final List<Entity> WANDERERS = new ArrayList<>();
   private static final List<ThrownEnderpearl> PEARLS = new ArrayList<>();
   private static final List<ItemFrame> FRAMES = new ArrayList<>();
   private static final List<ArmorStand> STANDS = new ArrayList<>();
   private static final List<OwnableEntity> PETS = new ArrayList<>();

   private static ClientLevel level;
   private static long builtAt = Long.MIN_VALUE;

   private EntityIndex() {
   }

   /** Dropped items. */
   public static List<ItemEntity> items(Minecraft mc) {
      ensure(mc);
      return ITEMS;
   }

   public static List<Villager> villagers(Minecraft mc) {
      ensure(mc);
      return VILLAGERS;
   }

   /** Wandering traders and llamas (what Trader ESP marks). */
   public static List<Entity> wanderers(Minecraft mc) {
      ensure(mc);
      return WANDERERS;
   }

   public static List<ThrownEnderpearl> pearls(Minecraft mc) {
      ensure(mc);
      return PEARLS;
   }

   public static List<ItemFrame> frames(Minecraft mc) {
      ensure(mc);
      return FRAMES;
   }

   public static List<ArmorStand> stands(Minecraft mc) {
      ensure(mc);
      return STANDS;
   }

   /** Tamed animals and anything else that has an owner (the owner id is what Name Intel reads). */
   public static List<OwnableEntity> pets(Minecraft mc) {
      ensure(mc);
      return PETS;
   }

   private static void ensure(Minecraft mc) {
      ClientLevel world = mc.level;
      if (world == null) {
         if (level != null) clear();
         return;
      }
      long now = world.getGameTime();
      if (world == level && now == builtAt) return;

      clear();
      level = world;
      builtAt = now;
      for (Entity entity : world.entitiesForRendering()) {
         if (entity instanceof ItemEntity item) ITEMS.add(item);
         else if (entity instanceof Villager villager) VILLAGERS.add(villager);
         else if (entity instanceof WanderingTrader || entity instanceof Llama) WANDERERS.add(entity);
         else if (entity instanceof ThrownEnderpearl pearl) PEARLS.add(pearl);
         else if (entity instanceof ItemFrame frame) FRAMES.add(frame);
         else if (entity instanceof ArmorStand stand) STANDS.add(stand);
         else if (entity instanceof OwnableEntity pet) PETS.add(pet);
      }
   }

   private static void clear() {
      ITEMS.clear();
      VILLAGERS.clear();
      WANDERERS.clear();
      PEARLS.clear();
      FRAMES.clear();
      STANDS.clear();
      PETS.clear();
      level = null;
      builtAt = Long.MIN_VALUE;
   }
}
