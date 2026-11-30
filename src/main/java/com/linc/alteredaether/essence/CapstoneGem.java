/*
 * Altered Aether
 * Copyright (C) 2026 Linc Stoel
 *
 * This program is free software: you can redistribute it and/or modify it under the terms of the GNU General Public
 * License as published by the Free Software Foundation, either version 3 of the License, or (at your option) any later
 * version.
 *
 * This program is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY; without even the implied
 * warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License along with this program. If not, see
 * <https://www.gnu.org/licenses/>.
 */
package com.linc.alteredaether.essence;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.ItemStack;

/**
 * Which gem a capstone holds, for its model: the gem spot on each face is a grey overlay tinted with {@link #tint()}. Every gem works the
 * same; a gem a pack adds to {@code #altered_aether:capstone_gems} shows as {@link #OTHER}.
 */
public enum CapstoneGem implements StringRepresentable {
    NONE("none", "", 0xFFFFFF),
    ZANITE("zanite", "aether:zanite_gemstone", 0x7D43D4),
    SKYJADE("skyjade", "deep_aether:skyjade", 0x45B879),
    GRAVITITE("gravitite", "altered_aether:enchanted_gravitite_ingot", 0xCB52C9),
    AMBROSIUM("ambrosium", "aether:ambrosium_shard", 0xFFD445),
    OTHER("other", "", 0xB8CEF9);

    private final String name;
    private final String item;
    private final int tint;

    CapstoneGem(String name, String item, int tint) {
        this.name = name;
        this.item = item;
        this.tint = tint;
    }

    /** The RGB the overlay is multiplied by: the old gem textures' main colour, lifted so the overlay's grey lands on it. */
    public int tint() {
        return tint;
    }

    /** The model's gem for {@code stack}, already known to be in the gem tag. */
    public static CapstoneGem of(ItemStack stack) {
        if (stack.isEmpty()) {
            return NONE;
        }
        String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        for (CapstoneGem gem : values()) {
            if (!gem.item.isEmpty() && gem.item.equals(id)) {
                return gem;
            }
        }
        return OTHER;
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}
