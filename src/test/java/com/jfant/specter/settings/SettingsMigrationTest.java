package com.jfant.specter.settings;

import com.jfant.specter.core.settings.BoolSetting;
import com.jfant.specter.core.settings.IntSetting;
import com.jfant.specter.core.settings.SettingGroup;
import com.jfant.specter.core.settings.Settings;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SettingsMigrationTest {
    private static BoolSetting bool(SettingGroup g, String name, boolean def) {
        return g.add(new BoolSetting.Builder().name(name).defaultValue(def).build());
    }

    private static IntSetting integer(SettingGroup g, String name, int def) {
        return g.add(new IntSetting.Builder().name(name).defaultValue(def).build());
    }

    /** Saves a "version 1" layout, with every setting changed from its default. */
    private static CompoundTag saveOld() {
        Settings old = new Settings();
        SettingGroup g = old.createGroup("General");
        SettingGroup h = old.createGroup("Render");
        bool(g, "chat-alert", false).set(true);
        bool(g, "toast-alert", false).set(true);
        integer(g, "range", 5).set(40);
        bool(g, "gone", false).set(true);
        bool(h, "glow", false).set(true);
        return old.toTag();
    }

    @Test
    void exactKeysStillLoad() {
        Settings s = new Settings();
        SettingGroup g = s.createGroup("General");
        SettingGroup h = s.createGroup("Render");
        BoolSetting chat = bool(g, "chat-alert", false);
        IntSetting range = integer(g, "range", 5);
        BoolSetting glow = bool(h, "glow", false);
        s.fromTag(saveOld());
        assertTrue(chat.get());
        assertEquals(40, range.get());
        assertTrue(glow.get());
    }

    @Test
    void renamedKeyLoadsIntoNewSetting() {
        Settings s = new Settings();
        SettingGroup g = s.createGroup("Alerts"); // group renamed too
        SettingGroup h = s.createGroup("Render");
        BoolSetting chat = bool(g, "chat", false);
        IntSetting range = integer(g, "scan-range", 5);
        bool(h, "glow", false);
        s.alias("chat-alert", "chat").alias("range", "scan-range");
        s.fromTag(saveOld());
        assertTrue(chat.get());
        assertEquals(40, range.get());
    }

    @Test
    void mergedKeysAndRemovedKeys() {
        Settings s = new Settings();
        SettingGroup g = s.createGroup("General");
        BoolSetting alert = bool(g, "alert", false);
        s.merge("alert", "chat-alert", "toast-alert");
        // "gone", "range" and "glow" have no counterpart: must be ignored without exceptions
        assertDoesNotThrow(() -> s.fromTag(saveOld()));
        assertTrue(alert.get());
    }

    @Test
    void movedBetweenGroupsKeepsValue() {
        Settings s = new Settings();
        SettingGroup g = s.createGroup("General");
        SettingGroup h = s.createGroup("Render");
        BoolSetting glow = bool(g, "glow", false); // used to live in Render
        bool(h, "other", false);
        s.fromTag(saveOld());
        assertTrue(glow.get());
    }

    @Test
    void newKeyWinsOverAlias() {
        Settings src = new Settings();
        SettingGroup sg = src.createGroup("General");
        bool(sg, "old-name", false).set(true);
        bool(sg, "new-name", true).set(false); // explicit non-default value under the new key
        CompoundTag saved = src.toTag();

        Settings s = new Settings();
        SettingGroup g = s.createGroup("General");
        BoolSetting n = bool(g, "new-name", true);
        s.alias("old-name", "new-name");
        s.fromTag(saved);
        assertFalse(n.get());
    }

    @Test
    void legacyLoaderTurnsTwoToggledKeysIntoOne() {
        Settings s = new Settings();
        SettingGroup g = s.createGroup("General");
        IntSetting mode = integer(g, "mode", 0);
        s.legacy("chat-alert", tag -> { if (tag.getBooleanOr("value", false)) mode.set(mode.get() + 1); });
        s.legacy("toast-alert", tag -> { if (tag.getBooleanOr("value", false)) mode.set(mode.get() + 10); });
        s.removed("gone");
        s.fromTag(saveOld());
        assertEquals(11, mode.get());
    }

    @Test
    void resetStillHappensBeforeLoad() {
        Settings s = new Settings();
        SettingGroup g = s.createGroup("General");
        BoolSetting chat = bool(g, "chat-alert", false);
        chat.set(true);
        s.fromTag(new CompoundTag());
        assertFalse(chat.get());
    }
}
