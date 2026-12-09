package com.jfant.specter.cave;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Predicts the natural noise caves around a spot from the world seed, off the render thread.
 *
 * <p>Each chunk is sampled on a coarse grid (a column every 4 blocks, a cell every 4 blocks of height) with
 * {@link SeedTerrain}, and remembered. Air that has ground above it in its column is cave air; air above the top
 * ground is open sky. Joined cave-air cells make a pocket; a pocket that touches open sky has an entrance.
 *
 * <p>CPU: one low-priority thread that works at most {@link #BUDGET_MS} out of every {@link #PERIOD_MS}, so it never
 * takes more than about a fifth of one core, and stops when everything in range is known.
 */
public final class SeedCaves {
   public static final int STEP = 4;
   public static final int COLS = 16 / STEP;
   static final byte SOLID = 0, CAVE = 1, OPEN = 2, FLUID = 3;
   private static final long PERIOD_MS = 250L;
   private static final long BUDGET_MS = 50L;
   private static final int MAX_CHUNKS = 6000;

   /** One predicted pocket. x/y/z is a cell of the pocket near its middle; blocks is the estimated volume. */
   public record Pocket(int x, int y, int z, int blocks, boolean entrance, int ex, int ey, int ez) {
      public int size() {
         return CaveAnalysis.sizeIndex(this.blocks);
      }
   }

   /** What the worker found last, sorted nearest first. pending = chunks in range not sampled yet. */
   public record Snapshot(long seed, List<Pocket> pockets, int chunks, int pending, double millisPerChunk) {
   }

   /** One chunk's grid, also readable from the main thread (immutable once published). */
   public static final class Grid {
      final int minY;
      final int ny;
      final byte[] cells;

      Grid(int minY, int ny) {
         this.minY = minY;
         this.ny = ny;
         this.cells = new byte[COLS * COLS * ny];
      }

      int index(int col, int row, int iy) {
         return (iy * COLS + row) * COLS + col;
      }

      /** The cell at a sampled block x, y, z of this chunk, or -1 outside the sampled height. */
      public int at(int localX, int y, int localZ) {
         int iy = Math.floorDiv(y - this.minY, STEP);
         if (iy < 0 || iy >= this.ny) return -1;
         return this.cells[this.index(localX / STEP, localZ / STEP, iy)];
      }

      public boolean solidDeep(int localX, int y, int localZ, int cellsBelowTop) {
         int iy = Math.floorDiv(y - this.minY, STEP);
         if (iy < 0 || iy + cellsBelowTop >= this.ny) return false;
         for (int k = 0; k <= cellsBelowTop; k++) {
            if (this.cells[this.index(localX / STEP, localZ / STEP, iy + k)] != SOLID) return false;
         }
         return true;
      }
   }

   private record Request(long seed, int cx, int cz, int range, int minY, int maxY, int minBlocks) {
   }

   private final Long2ObjectLinkedOpenHashMap<Grid> grids = new Long2ObjectLinkedOpenHashMap<>();
   private volatile Request request;
   private volatile Snapshot snapshot;
   private volatile Throwable failure;
   private ScheduledExecutorService worker;
   private SeedTerrain terrain;
   private Request analysed;
   private long analysedAt;
   private boolean dirty;
   private Long brokenSeed;
   private int gridMinY = Integer.MIN_VALUE, gridMaxY = Integer.MIN_VALUE;
   private long sampleNanos;
   private int sampled;

   public synchronized void start() {
      if (this.worker != null) return;
      this.worker = Executors.newSingleThreadScheduledExecutor(runnable -> {
         Thread thread = new Thread(runnable, "Specter Seed Caves");
         thread.setDaemon(true);
         thread.setPriority(Thread.MIN_PRIORITY);
         return thread;
      });
      this.worker.scheduleWithFixedDelay(this::step, 0L, PERIOD_MS, TimeUnit.MILLISECONDS);
   }

   public synchronized void stop() {
      if (this.worker != null) this.worker.shutdownNow();
      this.worker = null;
      this.request = null;
      this.snapshot = null;
   }

   /** Where to look. Cheap: call every tick. */
   public void look(long seed, int cx, int cz, int range, int minY, int maxY, int minBlocks) {
      Request r = this.request;
      if (r == null || r.seed != seed || r.cx != cx || r.cz != cz || r.range != range || r.minY != minY || r.maxY != maxY || r.minBlocks != minBlocks) {
         this.request = new Request(seed, cx, cz, range, minY, maxY, minBlocks);
      }
   }

   public Snapshot snapshot() {
      return this.snapshot;
   }

   /** Set when the worldgen could not be built or sampled (then the module says so instead of showing nothing). */
   public Throwable failure() {
      return this.failure;
   }

   /** A sampled chunk's grid, or null. Safe from any thread (grids are never changed once stored). */
   public Grid grid(int cx, int cz) {
      synchronized (this.grids) {
         return this.grids.get(ChunkPos.pack(cx, cz));
      }
   }

   private void step() {
      try {
         Request r = this.request;
         if (r == null) return;
         if (this.terrain == null || this.terrain.seed() != r.seed) {
            // building the worldgen is heavy: if it failed for this seed, do not retry it four times a second
            if (this.brokenSeed != null && this.brokenSeed == r.seed) return;
            try {
               this.terrain = new SeedTerrain(r.seed);
            } catch (Throwable t) {
               this.brokenSeed = r.seed;
               throw t;
            }
            this.clearGrids();
         }
         // cells from min-y to max-y; open sky is decided from the whole column, so no headroom is needed
         int lo = Math.max(SeedTerrain.MIN_Y, Math.floorDiv(r.minY, STEP) * STEP);
         int hi = Math.max(lo, Math.min(SeedTerrain.MIN_Y + SeedTerrain.HEIGHT - 1, r.maxY));
         if (lo != this.gridMinY || hi != this.gridMaxY) {
            this.gridMinY = lo;
            this.gridMaxY = hi;
            this.clearGrids();
         }

         long until = System.nanoTime() + BUDGET_MS * 1_000_000L;
         int pending = 0;
         // nearest chunks first: rings around the centre
         for (int ring = 0; ring <= r.range; ring++) {
            for (int dx = -ring; dx <= ring; dx++) {
               for (int dz = -ring; dz <= ring; dz++) {
                  if (Math.max(Math.abs(dx), Math.abs(dz)) != ring) continue;
                  int cx = r.cx + dx, cz = r.cz + dz;
                  if (this.grid(cx, cz) != null) continue;
                  if (System.nanoTime() > until || this.request != r) {
                     pending++;
                     continue;
                  }
                  this.sample(cx, cz);
                  this.dirty = true;
               }
            }
         }
         // while chunks are still coming in, join pockets at most once a second (the flood fill is not free)
         long now = System.nanoTime();
         // snapshot == null: the module was switched off and on again, with nothing new to sample
         if (this.snapshot == null || !r.equals(this.analysed) || this.dirty && (pending == 0 || now - this.analysedAt > 1_000_000_000L)) {
            this.dirty = false;
            this.analysed = r;
            this.analysedAt = now;
            this.snapshot = this.analyse(r, pending);
         } else if (this.snapshot != null && this.snapshot.pending != pending) {
            Snapshot s = this.snapshot;
            this.snapshot = new Snapshot(s.seed, s.pockets, s.chunks, pending, s.millisPerChunk);
         }
         this.failure = null;
      } catch (Throwable t) {
         // never let the scheduler die quietly; the module shows the reason
         this.failure = t;
      }
   }

   private void clearGrids() {
      synchronized (this.grids) {
         this.grids.clear();
      }
      this.analysed = null;
   }

   private void sample(int cx, int cz) {
      long t0 = System.nanoTime();
      int ny = (this.gridMaxY - this.gridMinY) / STEP + 1;
      Grid grid = new Grid(this.gridMinY, ny);
      for (int row = 0; row < COLS; row++) {
         for (int col = 0; col < COLS; col++) {
            NoiseColumn column = this.terrain.column(cx * 16 + col * STEP, cz * 16 + row * STEP);
            // open sky down to the highest non-air block of the whole column
            int top = SeedTerrain.MIN_Y - 1;
            for (int y = SeedTerrain.MIN_Y + SeedTerrain.HEIGHT - 1; y >= SeedTerrain.MIN_Y; y--) {
               if (!column.getBlock(y).isAir()) {
                  top = y;
                  break;
               }
            }
            for (int iy = 0; iy < ny; iy++) {
               int y = this.gridMinY + iy * STEP;
               BlockState state = column.getBlock(y);
               byte cell = y > top ? OPEN : state.isAir() ? CAVE : state.getFluidState().isEmpty() ? SOLID : FLUID;
               grid.cells[grid.index(col, row, iy)] = cell;
            }
         }
      }
      synchronized (this.grids) {
         this.grids.put(ChunkPos.pack(cx, cz), grid);
         while (this.grids.size() > MAX_CHUNKS) this.grids.removeFirst();
      }
      this.sampleNanos += System.nanoTime() - t0;
      this.sampled++;
   }

   /** Joins cave cells of all sampled chunks in range into pockets. */
   private Snapshot analyse(Request r, int pending) {
      int span = (2 * r.range + 1) * COLS;
      int ny = (this.gridMaxY - this.gridMinY) / STEP + 1;
      byte[] cells = new byte[span * span * ny];
      java.util.Arrays.fill(cells, SOLID);
      int chunks = 0;
      for (int dx = -r.range; dx <= r.range; dx++) {
         for (int dz = -r.range; dz <= r.range; dz++) {
            Grid g = this.grid(r.cx + dx, r.cz + dz);
            if (g == null || g.ny != ny) continue;
            chunks++;
            int ox = (dx + r.range) * COLS, oz = (dz + r.range) * COLS;
            for (int iy = 0; iy < ny; iy++) {
               for (int row = 0; row < COLS; row++) {
                  for (int col = 0; col < COLS; col++) {
                     cells[(iy * span + oz + row) * span + ox + col] = g.cells[g.index(col, row, iy)];
                  }
               }
            }
         }
      }
      List<Pocket> pockets = pockets(cells, span, ny, r.minBlocks, (r.cx - r.range) * 16, this.gridMinY, (r.cz - r.range) * 16);
      int px = r.cx * 16 + 8, pz = r.cz * 16 + 8;
      pockets.sort(Comparator.comparingDouble(p -> (double)(p.x - px) * (p.x - px) + (double)(p.z - pz) * (p.z - pz)));
      double perChunk = this.sampled == 0 ? 0.0 : this.sampleNanos / 1e6 / this.sampled;
      return new Snapshot(r.seed, List.copyOf(pockets), chunks, pending, perChunk);
   }

   /** Flood fill of CAVE cells (6-connected). Package-private for the unit test. */
   static List<Pocket> pockets(byte[] cells, int span, int ny, int minBlocks, int originX, int originY, int originZ) {
      List<Pocket> out = new ArrayList<>();
      boolean[] seen = new boolean[cells.length];
      IntArrayList stack = new IntArrayList();
      IntArrayList members = new IntArrayList();
      int layer = span * span;
      for (int start = 0; start < cells.length; start++) {
         if (cells[start] != CAVE || seen[start]) continue;
         members.clear();
         stack.add(start);
         seen[start] = true;
         long sx = 0, sy = 0, sz = 0;
         int entrance = -1;
         while (!stack.isEmpty()) {
            int i = stack.popInt();
            members.add(i);
            int x = i % span, z = (i / span) % span, y = i / layer;
            sx += x;
            sy += y;
            sz += z;
            for (int d = 0; d < 6; d++) {
               int nx = x + (d == 0 ? 1 : d == 1 ? -1 : 0);
               int nz = z + (d == 2 ? 1 : d == 3 ? -1 : 0);
               int nyy = y + (d == 4 ? 1 : d == 5 ? -1 : 0);
               if (nx < 0 || nz < 0 || nyy < 0 || nx >= span || nz >= span || nyy >= ny) continue;
               int n = (nyy * span + nz) * span + nx;
               byte c = cells[n];
               if (c == OPEN) {
                  if (entrance < 0 || y > entrance / layer) entrance = i;
               } else if (c == CAVE && !seen[n]) {
                  seen[n] = true;
                  stack.add(n);
               }
            }
         }
         int count = members.size();
         int blocks = count * STEP * STEP * STEP;
         if (blocks < minBlocks) continue;
         // the member nearest the middle, so the marker sits inside the cave
         double mx = (double)sx / count, my = (double)sy / count, mz = (double)sz / count;
         int best = members.getInt(0);
         double bestD = Double.MAX_VALUE;
         for (int k = 0; k < count; k++) {
            int i = members.getInt(k);
            double ddx = i % span - mx, ddz = (i / span) % span - mz, ddy = i / layer - my;
            double d = ddx * ddx + ddy * ddy + ddz * ddz;
            if (d < bestD) {
               bestD = d;
               best = i;
            }
         }
         int ex = 0, ey = 0, ez = 0;
         if (entrance >= 0) {
            ex = originX + (entrance % span) * STEP;
            ez = originZ + ((entrance / span) % span) * STEP;
            ey = originY + (entrance / layer) * STEP;
         }
         out.add(new Pocket(originX + (best % span) * STEP, originY + (best / layer) * STEP, originZ + ((best / span) % span) * STEP, blocks, entrance >= 0, ex, ey, ez));
      }
      return out;
   }

   /** Vanilla's rule for a typed seed: a number is used as is, any other text by its hash. */
   public static long parseSeed(String text) {
      String t = text == null ? "" : text.trim();
      if (t.isEmpty()) return 0L;
      try {
         return Long.parseLong(t);
      } catch (NumberFormatException e) {
         return t.hashCode();
      }
   }
}
