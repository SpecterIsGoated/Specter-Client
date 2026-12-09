package com.jfant.specter.notify;

import com.jfant.specter.bypass.BypassToast;
import com.jfant.specter.core.settings.BoolSetting;
import com.jfant.specter.core.settings.EnumSetting;
import com.jfant.specter.core.settings.Setting;
import com.jfant.specter.core.settings.SettingGroup;
import com.jfant.specter.core.settings.Settings;
import com.jfant.specter.core.systems.modules.Module;
import com.jfant.specter.util.Leaving;
import com.jfant.specter.webhook.Webhook;
import com.jfant.specter.webhook.WebhookSettings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The one alert block every finder shares: a group called "Alerts" with {@code notify} (Off / Chat / Toast / Both),
 * {@code sound}, an optional Discord webhook and an optional {@code disconnect}. Replaces the per-module mix of chat,
 * popup, ping, sound and big-alert switches.
 *
 * <pre>
 * private final Alerts alerts = new Alerts(this, this.settings.createGroup("Alerts"), "Stasis Finder", true);
 * ...
 * this.alerts.send(new ItemStack(Items.ENDER_PEARL), "Stasis pearl", "at 10, 64, 20");
 * </pre>
 *
 * Old saved keys: call {@link #migrate} once from the module constructor (after the settings exist).
 */
public final class Alerts {
   public enum Mode {
      Off,
      Chat,
      Toast,
      Both
   }

   private final Module module;
   private final String source;
   public final Setting<Mode> notify;
   public final Setting<Boolean> sound;
   public final Setting<Boolean> disconnect;
   private final WebhookSettings webhook;

   /**
    * @param source name shown on webhook messages
    * @param withDisconnect add the {@code disconnect} switch (off by default); only for modules where leaving makes sense
    */
   public Alerts(Module module, SettingGroup group, String source, boolean withDisconnect) {
      this(module, group, group, source, withDisconnect, Mode.Both, true);
   }

   /**
    * Only {@code notify} shows in {@code group}; {@code sound}, the webhook and {@code disconnect} go to {@code advanced}
    * (a folded section), so the default view of a finder carries one alert switch instead of three or four.
    */
   public Alerts(Module module, SettingGroup group, SettingGroup advanced, String source, boolean withDisconnect) {
      this(module, group, advanced, source, withDisconnect, Mode.Both, true);
   }

   public Alerts(Module module, SettingGroup group, String source, boolean withDisconnect, Mode defaultMode, boolean defaultSound) {
      this(module, group, group, source, withDisconnect, defaultMode, defaultSound);
   }

   /** Same, with other defaults for noisy detectors that should start quieter. */
   public Alerts(Module module, SettingGroup group, SettingGroup advanced, String source, boolean withDisconnect, Mode defaultMode, boolean defaultSound) {
      this.module = module;
      this.source = source;
      this.notify = group.add(
         new EnumSetting.Builder<Mode>().name("notify").description("How a new find is announced: in chat, as a toast, or both.").defaultValue(defaultMode).build()
      );
      this.sound = advanced.add(
         new BoolSetting.Builder().name("sound").description("Play a sound with the alert. Only you hear it.").defaultValue(defaultSound).visible(() -> this.notify.get() != Mode.Off).build()
      );
      this.webhook = new WebhookSettings(advanced, source);
      this.disconnect = withDisconnect
         ? advanced.add(new BoolSetting.Builder().name("disconnect").description("Leave the server when this alerts. Use it for finds you must not be around for.").defaultValue(false).build())
         : null;
   }

   public boolean chat() {
      Mode m = this.notify.get();
      return m == Mode.Chat || m == Mode.Both;
   }

   public boolean toast() {
      Mode m = this.notify.get();
      return m == Mode.Toast || m == Mode.Both;
   }

   public boolean webhookOn() {
      return this.webhook.enabled();
   }

   /** Chat + toast + sound according to the settings. Safe from any thread. */
   public void send(ItemStack icon, String title, String text) {
      this.send(icon, title, text, text);
   }

   /** Like {@link #send(ItemStack, String, String)} with a shorter text for the toast than for chat. */
   public void send(ItemStack icon, String title, String toastText, String chatText) {
      Minecraft mc = Minecraft.getInstance();
      if (!mc.isSameThread()) {
         mc.execute(() -> this.send(icon, title, toastText, chatText));
         return;
      }
      boolean chat = this.chat();
      boolean toast = this.toast();
      boolean sound = this.sound.get() && this.notify.get() != Mode.Off;
      if (chat) this.module.info("%s", new Object[]{chatText});
      if (toast) BypassToast.addOrUpdate(icon, title, Component.literal(toastText), sound);
      else if (sound) mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_PLING.value(), 1.6F, 1.0F));
   }

   public void send(String title, String text) {
      this.send(new ItemStack(Items.BELL), title, text);
   }

   /** Sends the embed to the webhook if one is set. */
   public void webhook(Webhook.Embed embed) {
      if (this.webhook.enabled()) this.webhook.send(embed);
   }

   /** Leaves the server when {@code disconnect} is on. Returns true if it did. */
   public boolean maybeDisconnect(String reason) {
      if (this.disconnect == null || !this.disconnect.get()) return false;
      Minecraft mc = Minecraft.getInstance();
      if (mc.getConnection() == null) return false;
      Leaving.onPurpose(this.source);
      mc.getConnection().getConnection().disconnect(Component.literal(reason));
      return true;
   }

   /**
    * Old chat / popup switches become {@code notify}. Pass the old keys a module had, or null for ones it never had.
    * Order of the saved keys does not matter and a missing key leaves its half of the default (on) alone.
    */
   public void migrate(String oldChatKey, String oldToastKey) {
      Settings s = this.module.settings;
      if (oldChatKey != null) s.legacy(oldChatKey, tag -> this.setBit(true, tag.getBooleanOr("value", false)));
      if (oldToastKey != null) s.legacy(oldToastKey, tag -> this.setBit(false, tag.getBooleanOr("value", false)));
   }

   /** An old sound switch (ping, big-alert...) now means {@code sound}. */
   public void migrateSound(String oldSoundKey) {
      this.module.settings.legacy(oldSoundKey, tag -> this.sound.set(tag.getBooleanOr("value", false)));
   }

   private void setBit(boolean chatBit, boolean on) {
      boolean chat = this.chat();
      boolean toast = this.toast();
      if (chatBit) chat = on;
      else toast = on;
      this.notify.set(chat ? (toast ? Mode.Both : Mode.Chat) : (toast ? Mode.Toast : Mode.Off));
   }
}
