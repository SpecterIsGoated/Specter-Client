package com.jfant.specter.reveal;

import com.jfant.specter.core.SpecterCore;
import com.jfant.specter.core.events.packets.PacketEvent;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundBundlePacket;

/**
 * The one listener on incoming packets for the base-finding modules that read chunk block entities, sounds and block
 * events (Base ESP, Name Intel). Sinks are called on the network thread with every packet, bundles already unpacked.
 * A sink must be cheap and thread-safe; remove it when the module switches off.
 */
public final class PacketTap {
   private static final List<Consumer<Packet<?>>> SINKS = new CopyOnWriteArrayList<>();
   private static boolean subscribed;

   private PacketTap() {
   }

   public static synchronized void add(Consumer<Packet<?>> sink) {
      if (!subscribed) {
         subscribed = true;
         SpecterCore.EVENT_BUS.subscribe(PacketTap.class);
      }
      if (!SINKS.contains(sink)) SINKS.add(sink);
   }

   public static void remove(Consumer<Packet<?>> sink) {
      SINKS.remove(sink);
   }

   @EventHandler
   private static void onPacket(PacketEvent.Receive event) {
      if (!SINKS.isEmpty()) dispatch(event.packet);
   }

   private static void dispatch(Packet<?> packet) {
      if (packet instanceof ClientboundBundlePacket bundle) {
         for (Packet<?> inner : bundle.subPackets()) dispatch(inner);
      } else {
         for (Consumer<Packet<?>> sink : SINKS) sink.accept(packet);
      }
   }
}
