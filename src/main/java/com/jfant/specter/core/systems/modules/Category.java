/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package com.jfant.specter.core.systems.modules;

import net.minecraft.world.item.ItemStack;

import java.util.function.Supplier;

public class Category {
    public final String name;
    public final Supplier<ItemStack> icon;
    private final int nameHash;

    public Category(String name, Supplier<ItemStack> icon) {
        this.name = name;
        this.nameHash = name.hashCode();
        this.icon = icon == null ? () -> ItemStack.EMPTY : icon;
    }

    public Category(String name) {
        this(name, null);
    }

    private ItemStack cachedIcon;

    /**
     * The icon for drawing, or EMPTY while item components are not bound yet (the GUI can be open over the title
     * screen during a resource reload, when building an ItemStack throws "Components not bound yet"). Built once.
     */
    public ItemStack iconSafe() {
        if (cachedIcon != null) return cachedIcon;
        try {
            ItemStack stack = icon.get();
            cachedIcon = stack == null ? ItemStack.EMPTY : stack;
            return cachedIcon;
        } catch (RuntimeException notReady) {
            return ItemStack.EMPTY;
        }
    }

    @Override
    public String toString() {
        return name;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Category category = (Category) o;
        return nameHash == category.nameHash;
    }

    @Override
    public int hashCode() {
        return nameHash;
    }
}
