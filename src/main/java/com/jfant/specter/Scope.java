package com.jfant.specter;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;

import java.util.regex.Pattern;

public final class Scope {
   private static final Pattern UNSAFE = Pattern.compile("[^a-zA-Z0-9._-]");

   // Called every tick by several modules: the result only changes with the server or the dimension,
   // so remember the last answer. One immutable holder keeps reads consistent across threads.
   private record Cached(String host, Object dimension, String result) {
   }

   private static volatile Cached cache = new Cached(null, null, "unknown_unknown");

   private Scope() {
   }

   public static String current(Minecraft mc) {
      ServerData server = mc.getCurrentServer();
      String host = server != null ? server.ip : (mc.isLocalServer() ? "singleplayer" : "unknown");
      Object dimension = mc.level != null ? mc.level.dimension() : null;

      Cached c = cache;
      if (c.host != null && c.dimension == dimension && c.host.equals(host)) return c.result;

      String dimensionName = mc.level != null ? mc.level.dimension().identifier().toString() : "unknown";
      String result = sanitise(host) + "_" + sanitise(dimensionName);
      cache = new Cached(host, dimension, result);
      return result;
   }

   public static String sanitise(String value) {
      return UNSAFE.matcher(value).replaceAll("_");
   }
}
