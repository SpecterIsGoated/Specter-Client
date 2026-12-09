package com.jfant.specter.cave;

import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterLists;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;

/**
 * The vanilla overworld's noise terrain for one seed, built from the game's own built-in worldgen data (the client is
 * never sent the server's worldgen registries). A column is what the noise stage makes before surface rules, carvers,
 * features and structures: stone, air, and the aquifers' water and lava. So it has the noise caves (cheese, spaghetti,
 * noodle) and their flooding, but not the older carver caves and ravines.
 *
 * <p>Not thread-safe: use one instance from one thread.
 */
public final class SeedTerrain {
   public static final int MIN_Y = -64;
   public static final int HEIGHT = 384;

   private static HolderLookup.Provider lookup;

   private final long seed;
   private final NoiseBasedChunkGenerator generator;
   private final RandomState random;
   private final LevelHeightAccessor heights = LevelHeightAccessor.create(MIN_Y, HEIGHT);

   public SeedTerrain(long seed) {
      HolderLookup.Provider registries = registries();
      Holder<NoiseGeneratorSettings> settings = registries.lookupOrThrow(Registries.NOISE_SETTINGS).getOrThrow(NoiseGeneratorSettings.OVERWORLD);
      var preset = registries.lookupOrThrow(Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST).getOrThrow(MultiNoiseBiomeSourceParameterLists.OVERWORLD);
      this.seed = seed;
      this.generator = new NoiseBasedChunkGenerator(MultiNoiseBiomeSource.createFromPreset(preset), settings);
      this.random = RandomState.create(registries.lookupOrThrow(Registries.NOISE), seed, settings.value());
   }

   /** The built-in registries take a moment to build, so they are built once and shared. */
   private static synchronized HolderLookup.Provider registries() {
      if (lookup == null) lookup = VanillaRegistries.createWorldLookup();
      return lookup;
   }

   public long seed() {
      return this.seed;
   }

   /** The noise column at a block x, z; {@code getBlock} takes the absolute y. */
   public NoiseColumn column(int x, int z) {
      return this.generator.getBaseColumn(x, z, this.heights, this.random);
   }

   /** Air in the noise stage (water and lava from aquifers are not air). */
   public static boolean air(BlockState state) {
      return state.isAir();
   }
}
