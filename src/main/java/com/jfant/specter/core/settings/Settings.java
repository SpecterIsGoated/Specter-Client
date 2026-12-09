/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package com.jfant.specter.core.settings;

import com.jfant.specter.core.gui.GuiTheme;
import com.jfant.specter.core.gui.widgets.containers.WContainer;
import com.jfant.specter.core.systems.modules.Module;
import com.jfant.specter.core.utils.misc.ISerializable;
import com.jfant.specter.core.utils.render.color.RainbowColors;
import com.jfant.specter.core.utils.render.color.SettingColor;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import org.jspecify.annotations.NonNull;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

public class Settings implements ISerializable<Settings>, Iterable<SettingGroup> {
    private SettingGroup defaultGroup;
    private boolean invalidate;

    public final List<SettingGroup> groups = new ArrayList<>(1);

    // Saved-key migration. old key -> current key / old key -> custom loader
    private final Map<String, String> aliases = new HashMap<>();
    private final Map<String, Consumer<CompoundTag>> legacy = new HashMap<>();

    /**
     * Declares that the setting saved under {@code oldName} is now called {@code newName}.
     * Several old names may point at one new setting (a merge); when the new name is itself present
     * in the saved data it wins and the aliases are skipped. The setting may also have moved to a
     * different group, groups are not part of the lookup for aliases. Names are matched case-sensitively
     * like the saved keys.
     */
    public Settings alias(String oldName, String newName) {
        if (oldName != null && newName != null && !oldName.equals(newName)) aliases.put(oldName, newName);
        return this;
    }

    /** Several old names for one setting (first argument is the NEW name), see {@link #alias(String, String)}. */
    public Settings merge(String newName, String... oldNames) {
        for (String old : oldNames) alias(old, newName);
        return this;
    }

    /**
     * Custom migration for a removed or reshaped key. {@code loader} gets the whole saved setting tag
     * (including its "name" and "value" entries) and applies it however it wants, for example turning
     * two old toggles into one enum. Only runs when the old key is not a live setting.
     */
    public Settings legacy(String oldName, Consumer<CompoundTag> loader) {
        if (oldName != null && loader != null) legacy.put(oldName, loader);
        return this;
    }

    /** Documents keys that were removed on purpose. Unknown keys are ignored anyway, this only wins over aliases and moves. */
    public Settings removed(String... oldNames) {
        for (String old : oldNames) {
            aliases.remove(old);
            legacy.put(old, tag -> {});
        }
        return this;
    }

    public void onActivated() {
        for (SettingGroup group : groups) {
            for (Setting<?> setting : group) {
                setting.onActivated();
            }
        }
    }

    public Setting<?> get(String name) {
        for (SettingGroup sg : this) {
            for (Setting<?> setting : sg) {
                if (name.equalsIgnoreCase(setting.name)) return setting;
            }
        }

        return null;
    }

    @SuppressWarnings("unchecked")
    public <T> Setting<T> get(String name, Class<T> tClass) {
        for (SettingGroup sg : this) {
            for (Setting<?> setting : sg) {
                Class<?> sClass = setting.getDefaultValue().getClass();
                if (name.equalsIgnoreCase(setting.name) && tClass.equals(sClass))
                    return (Setting<T>) setting;
            }
        }

        return null;
    }

    public void reset() {
        for (SettingGroup group : groups) {
            for (Setting<?> setting : group) {
                setting.reset();
            }
        }

        invalidate();
    }

    public void invalidate() {
        invalidate = true;
    }

    public SettingGroup getGroup(String name) {
        for (SettingGroup sg : this) {
            if (sg.name.equals(name)) return sg;
        }

        return null;
    }

    public int sizeGroups() {
        return groups.size();
    }

    public SettingGroup getDefaultGroup() {
        if (defaultGroup == null) defaultGroup = createGroup("General");
        return defaultGroup;
    }

    public SettingGroup createGroup(String name, boolean expanded) {
        SettingGroup group = new SettingGroup(name, expanded);
        groups.add(group);
        return group;
    }

    public SettingGroup createGroup(String name) {
        return createGroup(name, true);
    }

    @SuppressWarnings("unchecked")
    public void registerColorSettings(Module module) {
        for (SettingGroup group : this) {
            for (Setting<?> setting : group) {
                setting.module = module;

                if (setting instanceof ColorSetting) {
                    RainbowColors.addSetting((Setting<SettingColor>) setting);
                } else if (setting instanceof ColorListSetting) {
                    RainbowColors.addSettingList((Setting<List<SettingColor>>) setting);
                }
            }
        }
    }

    @SuppressWarnings("unchecked")
    public void unregisterColorSettings() {
        for (SettingGroup group : this) {
            for (Setting<?> setting : group) {
                if (setting instanceof ColorSetting) {
                    RainbowColors.removeSetting((Setting<SettingColor>) setting);
                } else if (setting instanceof ColorListSetting) {
                    RainbowColors.removeSettingList((Setting<List<SettingColor>>) setting);
                }
            }
        }
    }

    public void tick(WContainer settings, GuiTheme theme) {
        if (settings == null) return;

        for (SettingGroup group : groups) {
            for (Setting<?> setting : group) {
                boolean visible = setting.isVisible();

                if (visible != setting.lastWasVisible) {
                    invalidate();
                }

                setting.lastWasVisible = visible;
            }
        }

        if (invalidate) {
            settings.clear();
            settings.add(theme.settings(this)).expandX();
            invalidate = false;
        }
    }

    @Override
    public @NonNull Iterator<SettingGroup> iterator() {
        return groups.iterator();
    }

    @Override
    public CompoundTag toTag() {
        CompoundTag tag = new CompoundTag();

        ListTag groupsTag = new ListTag();
        for (SettingGroup group : groups) {
            if (group.wasChanged()) groupsTag.add(group.toTag());
        }
        if (!groupsTag.isEmpty()) tag.put("groups", groupsTag);

        return tag;
    }

    @Override
    public Settings fromTag(CompoundTag tag) {
        reset();

        ListTag groupsTag = tag.getListOrEmpty("groups");

        // Pass 1: exact matches (same group and name), remember which settings got their own saved value.
        // Entries that did not match are kept for pass 2.
        Set<Setting<?>> loaded = new HashSet<>();
        List<CompoundTag> pending = new ArrayList<>();

        for (Tag t : groupsTag) {
            if (!(t instanceof CompoundTag groupTag)) continue;

            SettingGroup sg = getGroup(groupTag.getStringOr("name", ""));
            if (sg != null) sg.sectionExpanded = groupTag.getBooleanOr("sectionExpanded", false);

            for (Tag st : groupTag.getListOrEmpty("settings")) {
                if (!(st instanceof CompoundTag settingTag)) continue;

                Setting<?> setting = sg == null ? null : sg.get(settingTag.getStringOr("name", ""));
                if (setting != null) {
                    setting.fromTag(settingTag);
                    loaded.add(setting);
                } else {
                    pending.add(settingTag);
                }
            }
        }

        // Pass 2: renamed, merged, moved or removed keys.
        for (CompoundTag settingTag : pending) {
            String old = settingTag.getStringOr("name", "");

            Consumer<CompoundTag> loader = legacy.get(old);
            if (loader != null) {
                loader.accept(settingTag);
                continue;
            }

            String target = aliases.get(old);
            Setting<?> setting = find(target != null ? target : old);
            if (setting == null || !loaded.add(setting)) continue; // removed key, or the new key already has its own value

            setting.fromTag(settingTag);
        }

        return this;
    }

    /** Exact (case sensitive) lookup across all groups, null when absent. */
    private Setting<?> find(String name) {
        for (SettingGroup sg : this) {
            Setting<?> setting = sg.get(name);
            if (setting != null) return setting;
        }
        return null;
    }
}
