package com.jfant.specter.gui.screen;

import com.jfant.specter.core.SpecterCore;
import com.jfant.specter.core.events.meteor.ModuleBindChangedEvent;
import com.jfant.specter.core.settings.Settings;
import com.jfant.specter.core.systems.modules.Module;
import com.jfant.specter.core.utils.misc.Keybind;
import com.jfant.specter.gui.PageActions;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import org.jetbrains.annotations.Nullable;

/** What a Sheet (or the HUD side panel) shows: a title, a description, settings and extra cards. */
final class Page {
   final Object key;
   final String title;
   final String description;
   final Settings settings;
   @Nullable
   final BooleanSupplier on;
   @Nullable
   final Runnable toggle;
   final List<Card> extras;
   /** Runs before each frame (pages whose extras follow a live list: friends, profiles). */
   @Nullable
   Runnable refresh;
   /** Runs when the sheet showing this page closes (ends a theme preview). */
   @Nullable
   Runnable onClose;
   /** Shows a back arrow in the sheet header. */
   @Nullable
   Runnable back;
   /** Extra entries for the sheet's "..." menu. */
   @Nullable
   java.util.function.Consumer<Popup.Menu> menu;
   /** Replaces Setting.wasChanged for the modified dots (theme editor: "overridden"). */
   @Nullable
   java.util.function.Predicate<com.jfant.specter.core.settings.Setting<?>> modified;
   /** Extras above the settings (theme grid). */
   boolean extrasFirst;

   Page(Object key, String title, String description, Settings settings, @Nullable BooleanSupplier on, @Nullable Runnable toggle, List<Card> extras) {
      this.key = key;
      this.title = title;
      this.description = description == null ? "" : description;
      this.settings = settings;
      this.on = on;
      this.toggle = toggle;
      this.extras = extras;
   }

   /** A module's page. Its bind, chat message and pin live in the Sheet header and "..." menu. */
   static Page of(Module module) {
      List<Card> extras = new ArrayList<>();
      if (module instanceof PageActions actions) {
         for (PageActions.Action action : actions.pageActions()) {
            extras.add(new ButtonCard(action.label(), action.description(), action.danger(), action.run()));
         }
      }

      return new Page(module, module.title, module.description, module.settings, module::isActive, module::toggle, extras);
   }

   /** The bind card, for places without the Sheet header (the HUD side panel). */
   static Card bindCard(Module module) {
      return new KeyCard(
         "Bind",
         "Press a key or a mouse button (not left or right) to toggle this module. Escape cancels, Delete clears.",
         () -> module.keybind,
         () -> SpecterCore.EVENT_BUS.post(ModuleBindChangedEvent.get(module)),
         () -> {
            module.keybind.set(Keybind.none());
            SpecterCore.EVENT_BUS.post(ModuleBindChangedEvent.get(module));
         }
      );
   }
}
