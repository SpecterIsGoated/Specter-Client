package com.jfant.specter.render;

import com.jfant.specter.SpecterClientAddon;
import com.jfant.specter.core.SpecterCore;
import com.mojang.blaze3d.platform.NativeImage;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

/**
 * Soft drop shadows and glows around rounded boxes, without shaders. Each (radius, sigma, outer) combination is
 * rasterised once on the CPU into its own atlas as a gaussian-blurred rounded box, then drawn as a 9-slice: four
 * corners from the tile, edges stretched from its straight middle, the centre solid (or left out for outer-only
 * shadows, which never darken a translucent card's inside). Never animate radius or sigma (each value is a new tile);
 * animate the colour's alpha instead.
 */
public final class SoftShadows {
   private static final Map<Key, Tile> tiles = new HashMap<>();
   /** Allocation-free lookup by (rc, sigma, outer); rc <= 64 and sigma <= 40. */
   private static final Tile[] FAST = new Tile[65 * 41 * 2];

   private static int fastIndex(int rc, int sigma, boolean outer) {
      return (rc * 41 + sigma) * 2 + (outer ? 1 : 0);
   }
   private static Identifier atlasId;
   private static DynamicTexture atlas;
   private static int atlasSize = 256;
   private static int nextId;
   private static int penX;
   private static int penY;
   private static int shelf;

   private SoftShadows() {
   }

   /**
    * A soft shadow under the box (gui units). {@code sigma} is the blur in gui px, {@code dy} moves it down,
    * {@code outer} keeps the box's inside clear.
    */
   public static void shadow(GuiGraphicsExtractor ctx, float left, float top, float right, float bottom, float radius, float sigma, int color, float dy, boolean outer) {
      if (color >>> 24 == 0) return;
      SmoothShapes.Space sp = SmoothShapes.Space.of(ctx, left, top + dy, right, bottom + dy, radius);
      if (sp == null) return;
      float scale = (float)sp.width() / Math.max(0.001F, right - left);
      int sig = Math.max(1, Math.round(sigma * scale));
      int w = sp.width();
      int h = sp.height();
      int rc = Math.min(Math.round(sp.r), Math.min(w, h) / 2 - 1);
      if (rc < 0) rc = 0;
      Tile tile = tile(rc, sig, outer);
      if (tile == null) return;
      int e = tile.extent();
      int hb = tile.half();
      // the box must be at least as big as the tile's box part, else shrink the corner pieces to fit
      if (w < 2 * hb || h < 2 * hb) {
         hb = Math.min(w, h) / 2;
         if (hb <= 0) return;
      }
      sp.begin(ctx);
      ensureAtlas();
      QuadBatch b = QuadBatch.textured(ctx, atlasId);
      if (b == null) {
         sp.end(ctx);
         return;
      }
      float s = atlasSize;
      int q = hb + e; // corner piece size
      int full = tile.size();
      int L = sp.left - e, T = sp.top - e, R = sp.right + e, B = sp.bottom + e;
      int u = tile.u(), v = tile.v();
      int qt = Math.min(q, full / 2); // texels per corner piece in the tile
      // corners
      b.textured(L, T, L + q, T + q, u / s, v / s, (u + qt) / s, (v + qt) / s, color, color);
      b.textured(R - q, T, R, T + q, (u + full - qt) / s, v / s, (u + full) / s, (v + qt) / s, color, color);
      b.textured(L, B - q, L + q, B, u / s, (v + full - qt) / s, (u + qt) / s, (v + full) / s, color, color);
      b.textured(R - q, B - q, R, B, (u + full - qt) / s, (v + full - qt) / s, (u + full) / s, (v + full) / s, color, color);
      float mid = (u + full / 2.0F) / s;
      float midV = (v + full / 2.0F) / s;
      if (R - q > L + q) {
         b.textured(L + q, T, R - q, T + q, mid, v / s, mid, (v + qt) / s, color, color);
         b.textured(L + q, B - q, R - q, B, mid, (v + full - qt) / s, mid, (v + full) / s, color, color);
      }
      if (B - q > T + q) {
         b.textured(L, T + q, L + q, B - q, u / s, midV, (u + qt) / s, midV, color, color);
         b.textured(R - q, T + q, R, B - q, (u + full - qt) / s, midV, (u + full) / s, midV, color, color);
         if (!outer && R - q > L + q) {
            float white = 2.0F / s;
            b.textured(L + q, T + q, R - q, B - q, white, white, white, white, color, color);
         }
      }
      b.submit(ctx);
      sp.end(ctx);
   }

   /** An accent glow around a box: an outer shadow with no offset. */
   public static void glow(GuiGraphicsExtractor ctx, float left, float top, float right, float bottom, float radius, float sigma, int color) {
      shadow(ctx, left, top, right, bottom, radius, sigma, color, 0.0F, true);
   }

   // ---- atlas -------------------------------------------------------------------------------------------------

   private static void ensureAtlas() {
      TextureRetirement.sweep();
      if (atlas == null) newAtlas(atlasSize, List.of());
   }

   private static void newAtlas(int size, List<Key> keep) {
      if (atlas != null) TextureRetirement.retire(atlasId);
      atlasSize = size;
      NativeImage image = new NativeImage(size, size, true);
      image.fillRect(0, 0, size, size, 0);
      image.fillRect(0, 0, 4, 4, -1);
      atlas = new DynamicTexture(() -> "specter-soft-shadows", image);
      atlasId = Identifier.fromNamespaceAndPath("specter-client", "soft_shadows_" + nextId++);
      SpecterCore.mc.getTextureManager().register(atlasId, atlas);
      tiles.clear();
      java.util.Arrays.fill(FAST, null);
      penX = 5;
      penY = 0;
      shelf = 4;
      for (Key k : keep) place(k);
      atlas.upload();
   }

   private static Tile tile(int rc, int sigma, boolean outer) {
      ensureAtlas();
      sigma = Math.min(sigma, 40);
      rc = Math.max(0, Math.min(rc, 64));
      sigma = Math.max(0, sigma);
      Tile fast = FAST[fastIndex(rc, sigma, outer)];
      if (fast != null) return fast;
      Key key = new Key(rc, sigma, outer);
      Tile t = tiles.get(key);
      if (t != null) return t;
      int size = key.size();
      if (fits(size)) {
         t = place(key);
         atlas.upload();
         return t;
      }
      if (tiles.size() > 96) {
         SpecterClientAddon.LOG.warn("Specter shadows: {} shadow tiles, starting over", tiles.size());
         newAtlas(atlasSize, List.of(key));
         return tiles.get(key);
      }
      List<Key> keep = new ArrayList<>(tiles.keySet());
      keep.add(key);
      int s = atlasSize * 2;
      while (s < size + 6) s *= 2;
      if (s > 2048) {
         newAtlas(Math.max(atlasSize, Math.min(2048, s)), List.of(key));
      } else {
         newAtlas(s, keep);
      }
      return tiles.get(key);
   }

   private static boolean fits(int size) {
      int x = penX, y = penY;
      if (x + size > atlasSize) y += shelf + 1;
      return y + size <= atlasSize && size <= atlasSize;
   }

   private static Tile place(Key key) {
      int size = key.size();
      if (penX + size > atlasSize) {
         penX = 0;
         penY += shelf + 1;
         shelf = 0;
      }
      Tile t = new Tile(penX, penY, size, key.extent(), key.half());
      draw(atlas.getPixels(), t, key);
      tiles.put(key, t);
      FAST[fastIndex(key.rc(), key.sigma(), key.outer())] = t;
      penX += size + 1;
      shelf = Math.max(shelf, size);
      return t;
   }

   private static void draw(NativeImage image, Tile t, Key key) {
      int size = t.size();
      float half = t.half();
      float r = Math.min(key.rc(), half);
      float sig = key.sigma();
      float c = size / 2.0F;
      for (int y = 0; y < size; y++) {
         for (int x = 0; x < size; x++) {
            if (t.u() + x >= image.getWidth() || t.v() + y >= image.getHeight()) continue;
            float px = x + 0.5F - c, py = y + 0.5F - c;
            float qx = Math.abs(px) - (half - r), qy = Math.abs(py) - (half - r);
            float ox = Math.max(qx, 0), oy = Math.max(qy, 0);
            float d = (float)Math.sqrt(ox * ox + oy * oy) + Math.min(Math.max(qx, qy), 0) - r;
            float a = 0.5F * erfc(d / (sig * 1.41421356F));
            if (key.outer()) a *= Math.clamp(0.5F + d, 0.0F, 1.0F);
            int alpha = Math.round(Math.clamp(a, 0.0F, 1.0F) * 255.0F);
            image.setPixel(t.u() + x, t.v() + y, alpha << 24 | 0xFFFFFF);
         }
      }
   }

   /** Complementary error function (Abramowitz and Stegun 7.1.26, max error 1.5e-7). */
   private static float erfc(float x) {
      float z = Math.abs(x);
      float t = 1.0F / (1.0F + 0.3275911F * z);
      float y = t * (0.254829592F + t * (-0.284496736F + t * (1.421413741F + t * (-1.453152027F + t * 1.061405429F)))) * (float)Math.exp(-z * z);
      return x >= 0 ? y : 2.0F - y;
   }

   private record Key(int rc, int sigma, boolean outer) {
      int extent() {
         return 3 * this.sigma + 1;
      }

      int half() {
         return this.rc + 1;
      }

      int size() {
         return 2 * (this.half() + this.extent());
      }
   }

   private record Tile(int u, int v, int size, int extent, int half) {
   }
}
