package com.jfant.specter.cave;

import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.NoiseColumn;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SeedTerrainTest {
   @BeforeAll
   static void boot() {
      SharedConstants.tryDetectVersion();
      Bootstrap.bootStrap();
   }

   @Test
   void columnsLookLikeTerrain() {
      long t0 = System.nanoTime();
      SeedTerrain terrain = new SeedTerrain(6608149111735331168L);
      long t1 = System.nanoTime();
      int stoneAtZero = 0, airHigh = 0, n = 0, caveAir = 0;
      for (int x = 0; x < 64; x += 4) {
         for (int z = 0; z < 64; z += 4) {
            NoiseColumn c = terrain.column(x, z);
            n++;
            if (!c.getBlock(0).isAir()) stoneAtZero++;
            if (c.getBlock(300).isAir()) airHigh++;
            for (int y = -50; y < 40; y++) if (c.getBlock(y).isAir()) caveAir++;
         }
      }
      long t2 = System.nanoTime();
      System.out.printf("SeedTerrain: build %.0f ms, %d columns in %.1f ms (%.2f ms each), stone@0 %d, air@300 %d, cave air cells %d%n",
         (t1 - t0) / 1e6, n, (t2 - t1) / 1e6, (t2 - t1) / 1e6 / n, stoneAtZero, airHigh, caveAir);
      assertTrue(airHigh == n, "air at y 300");
      assertTrue(stoneAtZero > n / 2, "mostly solid at y 0");
   }

   @Test
   void pocketsJoinAndFindEntrances() {
      // 4 x 4 columns, 3 layers: a 2-cell cave at the bottom joined to open sky through the middle layer, and a lone cell
      int span = 4, ny = 3;
      byte[] cells = new byte[span * span * ny];
      cells[(2 * span + 0) * span + 0] = SeedCaves.OPEN;
      cells[(1 * span + 0) * span + 0] = SeedCaves.CAVE;
      cells[(0 * span + 0) * span + 0] = SeedCaves.CAVE;
      cells[(0 * span + 3) * span + 3] = SeedCaves.CAVE;
      var pockets = SeedCaves.pockets(cells, span, ny, 0, 100, -64, 200);
      assertEquals(2, pockets.size());
      var joined = pockets.stream().filter(p -> p.blocks() == 2 * 64).findFirst().orElseThrow();
      assertTrue(joined.entrance());
      assertEquals(-60, joined.ey());
      var lone = pockets.stream().filter(p -> p.blocks() == 64).findFirst().orElseThrow();
      assertFalse(lone.entrance());
      assertEquals(112, lone.x());
      assertEquals(212, lone.z());
      assertEquals(1, SeedCaves.pockets(cells, span, ny, 100, 0, 0, 0).size());
   }

   @Test
   void seedTextFollowsVanilla() {
      assertEquals(6608149111735331168L, SeedCaves.parseSeed(" 6608149111735331168 "));
      assertEquals("abc".hashCode(), SeedCaves.parseSeed("abc"));
   }

   @Test
   void scannerFindsCavesAroundSpawn() throws Exception {
      SeedCaves caves = new SeedCaves();
      caves.start();
      try {
         caves.look(6608149111735331168L, 0, 0, 3, -64, 128, 5000);
         SeedCaves.Snapshot s = null;
         for (int i = 0; i < 400; i++) {
            Thread.sleep(50);
            s = caves.snapshot();
            if (caves.failure() != null) throw new AssertionError(caves.failure());
            if (s != null && s.pending() == 0 && s.chunks() == 49) break;
         }
         assertTrue(s != null && s.chunks() == 49, "all 49 chunks sampled");
         System.out.printf("SeedCaves: %d pockets >= 5000 blocks in 7x7 chunks, %.1f ms per chunk, nearest %s%n",
            s.pockets().size(), s.millisPerChunk(), s.pockets().isEmpty() ? "-" : s.pockets().get(0));
         assertTrue(!s.pockets().isEmpty(), "some big noise cave within 3 chunks of 0,0");
      } finally {
         caves.stop();
      }
   }

   /**
    * Cross-check aid (runs only with -Dseedcheck.out=FILE): for every 16-block column in the owner's test area, the
    * fraction of 4-block samples from y -56 to 40 that the seed says are cave air (air with ground above it).
    */
   @Test
   void writeSeedCheckCsv() throws Exception {
      String out = System.getProperty("seedcheck.out");
      org.junit.jupiter.api.Assumptions.assumeTrue(out != null && !out.isBlank(), "set -Dseedcheck.out to write the CSV");
      SeedTerrain terrain = new SeedTerrain(6608149111735331168L);
      StringBuilder sb = new StringBuilder("x,z,cave_fraction,top_y" + System.lineSeparator());
      for (int x = 99600; x <= 100400; x += 16) {
         for (int z = 109600; z <= 110400; z += 16) {
            NoiseColumn c = terrain.column(x, z);
            int top = SeedTerrain.MIN_Y - 1;
            for (int y = SeedTerrain.MIN_Y + SeedTerrain.HEIGHT - 1; y >= SeedTerrain.MIN_Y; y--) {
               if (!c.getBlock(y).isAir()) {
                  top = y;
                  break;
               }
            }
            int cave = 0, n = 0;
            for (int y = -56; y <= 40; y += 4) {
               n++;
               if (y < top && c.getBlock(y).isAir()) cave++;
            }
            sb.append(x).append(',').append(z).append(',').append(String.format(java.util.Locale.ROOT, "%.3f", cave / (double) n)).append(',').append(top).append(System.lineSeparator());
         }
      }
      java.nio.file.Files.writeString(java.nio.file.Path.of(out), sb.toString());
   }
}
