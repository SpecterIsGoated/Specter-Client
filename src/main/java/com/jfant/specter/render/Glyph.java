package com.jfant.specter.render;

/**
 * Small icons drawn from distance functions (no image assets), crisp at any GUI scale. Coordinates are in a unit square,
 * y down. Each glyph returns the distance (in units) from a point to its ink; negative is inside.
 */
public enum Glyph {
   CHEVRON_RIGHT,
   CHEVRON_DOWN,
   CHEVRON_LEFT,
   CHEVRON_UP,
   CHECK,
   CLOSE,
   PLUS,
   MINUS,
   SEARCH,
   STAR,
   STAR_FILLED,
   DOT,
   GRIP,
   GRID,
   LIST,
   MORE,
   RESET,
   PIN;

   private static final float W = 0.075F; // half stroke width

   float distance(float x, float y) {
      return switch (this) {
         case CHEVRON_RIGHT -> Math.min(seg(x, y, 0.38F, 0.2F, 0.64F, 0.5F), seg(x, y, 0.64F, 0.5F, 0.38F, 0.8F)) - W;
         case CHEVRON_LEFT -> Math.min(seg(x, y, 0.62F, 0.2F, 0.36F, 0.5F), seg(x, y, 0.36F, 0.5F, 0.62F, 0.8F)) - W;
         case CHEVRON_DOWN -> Math.min(seg(x, y, 0.2F, 0.38F, 0.5F, 0.64F), seg(x, y, 0.5F, 0.64F, 0.8F, 0.38F)) - W;
         case CHEVRON_UP -> Math.min(seg(x, y, 0.2F, 0.62F, 0.5F, 0.36F), seg(x, y, 0.5F, 0.36F, 0.8F, 0.62F)) - W;
         case CHECK -> Math.min(seg(x, y, 0.18F, 0.52F, 0.41F, 0.74F), seg(x, y, 0.41F, 0.74F, 0.82F, 0.28F)) - W;
         case CLOSE -> Math.min(seg(x, y, 0.24F, 0.24F, 0.76F, 0.76F), seg(x, y, 0.76F, 0.24F, 0.24F, 0.76F)) - W;
         case PLUS -> Math.min(seg(x, y, 0.5F, 0.18F, 0.5F, 0.82F), seg(x, y, 0.18F, 0.5F, 0.82F, 0.5F)) - W;
         case MINUS -> seg(x, y, 0.18F, 0.5F, 0.82F, 0.5F) - W;
         case SEARCH -> Math.min(Math.abs(len(x - 0.43F, y - 0.43F) - 0.24F), seg(x, y, 0.61F, 0.61F, 0.84F, 0.84F)) - W;
         case STAR -> Math.abs(star(x, y)) - W * 0.8F;
         case STAR_FILLED -> star(x, y);
         case DOT -> len(x - 0.5F, y - 0.5F) - 0.2F;
         case GRIP -> {
            float d = 9;
            for (int i = 0; i < 6; i++) d = Math.min(d, len(x - (0.36F + 0.28F * (i % 2)), y - (0.22F + 0.28F * (i / 2))) - 0.085F);
            yield d;
         }
         case GRID -> {
            float d = 9;
            for (int i = 0; i < 4; i++) d = Math.min(d, box(x - (0.31F + 0.38F * (i % 2)), y - (0.31F + 0.38F * (i / 2)), 0.13F, 0.13F) - 0.04F);
            yield d;
         }
         case LIST -> Math.min(seg(x, y, 0.2F, 0.28F, 0.8F, 0.28F), Math.min(seg(x, y, 0.2F, 0.5F, 0.8F, 0.5F), seg(x, y, 0.2F, 0.72F, 0.8F, 0.72F))) - W * 0.85F;
         case MORE -> Math.min(len(x - 0.2F, y - 0.5F), Math.min(len(x - 0.5F, y - 0.5F), len(x - 0.8F, y - 0.5F))) - 0.09F;
         case RESET -> {
            float a = (float)Math.atan2(y - 0.5F, x - 0.5F);
            float ring = Math.abs(len(x - 0.5F, y - 0.5F) - 0.28F) - W;
            // open the ring at the top right, where the arrow head sits
            if (a > -1.75F && a < -0.35F) ring = Math.max(ring, 0.06F);
            float head = tri(x, y, 0.72F, 0.14F, 0.78F, 0.42F, 0.52F, 0.34F);
            yield Math.min(ring, head);
         }
         case PIN -> Math.min(len(x - 0.5F, y - 0.38F) - 0.2F, seg(x, y, 0.5F, 0.5F, 0.5F, 0.86F) - W);
      };
   }

   private static float len(float x, float y) {
      return (float)Math.sqrt(x * x + y * y);
   }

   private static float seg(float px, float py, float ax, float ay, float bx, float by) {
      float vx = bx - ax, vy = by - ay, wx = px - ax, wy = py - ay;
      float t = Math.clamp((wx * vx + wy * vy) / (vx * vx + vy * vy), 0.0F, 1.0F);
      return len(wx - vx * t, wy - vy * t);
   }

   private static float box(float x, float y, float hx, float hy) {
      float qx = Math.abs(x) - hx, qy = Math.abs(y) - hy;
      return len(Math.max(qx, 0), Math.max(qy, 0)) + Math.min(Math.max(qx, qy), 0);
   }

   /** Signed distance to a triangle. */
   private static float tri(float px, float py, float ax, float ay, float bx, float by, float cx, float cy) {
      float d = Math.min(seg(px, py, ax, ay, bx, by), Math.min(seg(px, py, bx, by, cx, cy), seg(px, py, cx, cy, ax, ay)));
      float s1 = (bx - ax) * (py - ay) - (by - ay) * (px - ax);
      float s2 = (cx - bx) * (py - by) - (cy - by) * (px - bx);
      float s3 = (ax - cx) * (py - cy) - (ay - cy) * (px - cx);
      boolean inside = (s1 >= 0 && s2 >= 0 && s3 >= 0) || (s1 <= 0 && s2 <= 0 && s3 <= 0);
      return inside ? -d : d;
   }

   /** Signed distance to a five-pointed star. */
   private static float star(float x, float y) {
      float cx = 0.5F, cy = 0.53F, outer = 0.4F, inner = 0.17F;
      float[] vx = new float[10], vy = new float[10];
      for (int i = 0; i < 10; i++) {
         double ang = -Math.PI / 2 + i * Math.PI / 5;
         float r = i % 2 == 0 ? outer : inner;
         vx[i] = cx + (float)Math.cos(ang) * r;
         vy[i] = cy + (float)Math.sin(ang) * r;
      }
      float d = 9;
      boolean inside = false;
      for (int i = 0, j = 9; i < 10; j = i++) {
         d = Math.min(d, seg(x, y, vx[j], vy[j], vx[i], vy[i]));
         if ((vy[i] > y) != (vy[j] > y) && x < (vx[j] - vx[i]) * (y - vy[i]) / (vy[j] - vy[i]) + vx[i]) inside = !inside;
      }
      return inside ? -d : d;
   }
}
