package com.jfant.specter.reveal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

class BaseClustersTest {
   private static long p(int x, int y, int z) {
      return BlockPos.asLong(x, y, z);
   }

   @Test
   void chainsJoinAndFarGroupsStaySeparate() {
      // a chain of chests 8 blocks apart is one base, a lone pair 500 blocks away is another
      long[] pos = {p(0, 64, 0), p(8, 64, 0), p(16, 64, 0), p(24, 64, 0), p(500, 30, 500), p(503, 30, 500)};
      double[] w = {1, 1, 3, 5, 8, 1};
      BaseClusters.Result r = BaseClusters.build(pos, w, 10, 2);
      assertEquals(2, r.clusters().size());
      assertEquals(r.clusterOf()[0], r.clusterOf()[3]);
      assertEquals(r.clusterOf()[4], r.clusterOf()[5]);
      assertTrue(r.clusterOf()[0] != r.clusterOf()[4]);
      BaseClusters.Cluster base = r.clusters().get(r.clusterOf()[0]);
      assertEquals(4, base.size());
      assertEquals(10.0, base.score(), 1e-9);
      assertEquals(0, base.minX());
      assertEquals(24, base.maxX());
   }

   @Test
   void loneBlocksAndNegativeCoordinates() {
      long[] pos = {p(-5, -60, -5), p(-9, -60, -9), p(200, 10, 200)};
      BaseClusters.Result r = BaseClusters.build(pos, new double[] {1, 1, 1}, 10, 2);
      assertEquals(1, r.clusters().size());
      assertEquals(-1, r.clusterOf()[2]);
      assertEquals(r.clusterOf()[0], r.clusterOf()[1]);
      assertEquals(-9, r.clusters().get(0).minX());
   }

   @Test
   void tooFewBlocksGivesNoClusters() {
      BaseClusters.Result r = BaseClusters.build(new long[] {p(1, 1, 1)}, new double[] {1}, 10, 2);
      assertTrue(r.clusters().isEmpty());
   }
}
