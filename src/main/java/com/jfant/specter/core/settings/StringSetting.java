/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package com.jfant.specter.core.settings;

import com.jfant.specter.core.gui.utils.CharFilter;
import com.jfant.specter.core.gui.widgets.input.WTextBox;
import net.minecraft.nbt.CompoundTag;

import java.util.function.Consumer;

public class StringSetting extends Setting<String> {
    public final String placeholder;
    public final Class<? extends WTextBox.Renderer> renderer;
    public final CharFilter filter;
    public final boolean wide;
    /**
     * When set, the value is a set of these words separated by spaces (or commas when typed by hand), and the GUI
     * shows one toggle chip per choice instead of a text field. Saved as the same string, so configs stay compatible.
     */
    public String[] choices;

    public StringSetting(String name, String description, String defaultValue, Consumer<String> onChanged, Consumer<Setting<String>> onModuleActivated, IVisible visible, String placeholder, Class<? extends WTextBox.Renderer> renderer, CharFilter filter, boolean wide) {
        super(name, description, defaultValue, onChanged, onModuleActivated, visible);

        this.placeholder = placeholder;
        this.renderer = renderer;
        this.filter = filter;
        this.wide = wide;
    }

    @Override
    protected String parseImpl(String str) {
        return str;
    }

    @Override
    protected boolean isValueValid(String value) {
        if (filter == null) return true;
        for (int i = 0; i < value.length(); i++) {
            if (!filter.filter(value, value.charAt(i))) return false;
        }
        return true;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putString("value", get());

        return tag;
    }

    @Override
    public String load(CompoundTag tag) {
        set(tag.getStringOr("value", ""));

        return get();
    }

    public static class Builder extends SettingBuilder<Builder, String, StringSetting> {
        private String placeholder;
        private Class<? extends WTextBox.Renderer> renderer;
        private CharFilter filter;
        private boolean wide;

        public Builder() {
            super("");
        }

        private String[] choices;

        /** Shows a multi-select (toggle chips) for these words instead of a text field. */
        public Builder choices(String... choices) {
            this.choices = choices;
            return this;
        }

        public Builder placeholder(String placeholder) {
            this.placeholder = placeholder;
            return this;
        }

        public Builder renderer(Class<? extends WTextBox.Renderer> renderer) {
            this.renderer = renderer;
            return this;
        }

        public Builder filter(CharFilter filter) {
            this.filter = filter;
            return this;
        }

        public Builder wide() {
            wide = true;
            return this;
        }

        @Override
        public StringSetting build() {
            StringSetting setting = new StringSetting(name, description, defaultValue, onChanged, onModuleActivated, visible, placeholder, renderer, filter, wide);
            setting.choices = choices;
            return setting;
        }
    }
}
