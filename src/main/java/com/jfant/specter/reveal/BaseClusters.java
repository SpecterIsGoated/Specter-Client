package com.jfant.specter.reveal;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;

/**
 * Groups the recorded blocks of Base ESP into bases: points closer than {@code radius} blocks (per axis) to each other
 * end up in the same cluster, however long the chain. Pure arrays in, arrays out, so it can run on a worker thread and
 * be tested without a game.
 */
public final class BaseClusters {
   private BaseClusters() {
   }

   /** @param members indexes into the position array the cluster was built from */
   public record Cluster(int minX, int minY, int minZ, int maxX, int maxY, int maxZ, int size, double score, int[] members) {
      public double centerX() {
         return (this.minX + this.maxX + 1) / 2.0;
      }

      public double centerY() {
         return (this.minY + this.maxY + 1) / 2.0;
      }

      public double centerZ() {
         return (this.minZ + this.maxZ + 1) / 2.0;
      }
   }

   /** @param source the position array this was built from (so a caller can tell if it is still current) */
   public record Result(long[] source, int[] clusterOf, List<Cluster> clusters) {
   }

   public static final Result EMPTY = new Result(new long[0], new int[0], List.of());

   /**
    * @param positions packed block positions (BlockPos.asLong)
    * @param weights loot weight of each position, same length
    * @param radius two blocks within this many blocks on every axis are in the same base
    * @param minSize clusters with fewer blocks are not reported (their blocks get cluster -1)
    */
   public static Result build(long[] positions, double[] weights, int radius, int minSize) {
      int n = positions.length;
      int[] clusterOf = new int[n];
      java.util.Arrays.fill(clusterOf, -1);
      if (n < Math.max(2, minSize)) return new Result(positions, clusterOf, List.of());

      int cell = Math.max(1, radius);
      int[] x = new int[n], y = new int[n], z = new int[n];
      Long2ObjectOpenHashMap<IntArrayList> grid = new Long2ObjectOpenHashMap<>(n);
      for (int i = 0; i < n; i++) {
         x[i] = BlockPos.getX(positions[i]);
         y[i] = BlockPos.getY(positions[i]);
         z[i] = BlockPos.getZ(positions[i]);
         grid.computeIfAbsent(cellKey(Math.floorDiv(x[i], cell), Math.floorDiv(y[i], cell), Math.floorDiv(z[i], cell)), k -> new IntArrayList()).add(i);
      }

      int[] parent = new int[n];
      for (int i = 0; i < n; i++) parent[i] = i;

      for (int i = 0; i < n; i++) {
         int cx = Math.floorDiv(x[i], cell), cy = Math.floorDiv(y[i], cell), cz = Math.floorDiv(z[i], cell);
         for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
               for (int dz = -1; dz <= 1; dz++) {
                  IntArrayList bucket = grid.get(cellKey(cx + dx, cy + dy, cz + dz));
                  if (bucket == null) continue;
                  for (int k = 0; k < bucket.size(); k++) {
                     int j = bucket.getInt(k);
                     if (j > i && Math.abs(x[i] - x[j]) <= radius && Math.abs(y[i] - y[j]) <= radius && Math.abs(z[i] - z[j]) <= radius) union(parent, i, j);
                  }
               }
            }
         }
      }

      // gather members per root
      Long2ObjectOpenHashMap<IntArrayList> byRoot = new Long2ObjectOpenHashMap<>();
      for (int i = 0; i < n; i++) byRoot.computeIfAbsent(find(parent, i), k -> new IntArrayList()).add(i);

      List<Cluster> out = new ArrayList<>();
      for (IntArrayList list : byRoot.values()) {
         if (list.size() < minSize) continue;
         int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
         int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
         double score = 0.0;
         for (int k = 0; k < list.size(); k++) {
            int i = list.getInt(k);
            minX = Math.min(minX, x[i]); maxX = Math.max(maxX, x[i]);
            minY = Math.min(minY, y[i]); maxY = Math.max(maxY, y[i]);
            minZ = Math.min(minZ, z[i]); maxZ = Math.max(maxZ, z[i]);
            score += weights[i];
         }
         int id = out.size();
         for (int k = 0; k < list.size(); k++) clusterOf[list.getInt(k)] = id;
         out.add(new Cluster(minX, minY, minZ, maxX, maxY, maxZ, list.size(), score, list.toIntArray()));
      }
      return new Result(positions, clusterOf, out);
   }

   private static long cellKey(int cx, int cy, int cz) {
      return ((long)(cx & 0x1FFFFF)) | ((long)(cz & 0x1FFFFF)) << 21 | ((long)(cy & 0x3FFFFF)) << 42;
   }

   private static int find(int[] parent, int i) {
      while (parent[i] != i) {
         parent[i] = parent[parent[i]];
         i = parent[i];
      }
      return i;
   }

   private static void union(int[] parent, int a, int b) {
      int ra = find(parent, a), rb = find(parent, b);
      if (ra != rb) parent[Math.max(ra, rb)] = Math.min(ra, rb);
   }
}
