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
package com.linc.alteredaether;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;

/** Tags this mod reads. */
public final class AATags {
    /** Structures that never start where they would cut into a landmark, giant, lake or river (see SiteClearance). */
    public static final TagKey<net.minecraft.world.level.levelgen.structure.Structure> CLEAR_OF_SITES =
            TagKey.create(Registries.STRUCTURE, AlteredAether.id("clear_of_sites"));
    /** Structures that, finding no spot at their chunk, try a few chunks round it (see NearbyTries). */
    public static final TagKey<net.minecraft.world.level.levelgen.structure.Structure> NEARBY_TRIES =
            TagKey.create(Registries.STRUCTURE, AlteredAether.id("nearby_tries"));
    /** Ores that falling and long-fallen boulders never carry, whatever the Aether's biomes generate. */
    public static final TagKey<Block> BOULDER_ORE_BLACKLIST =
            TagKey.create(Registries.BLOCK, AlteredAether.id("boulder_ore_blacklist"));
    /** Blocks breezes may spawn on naturally. */
    public static final TagKey<Block> BREEZE_SPAWNABLE_ON =
            TagKey.create(Registries.BLOCK, AlteredAether.id("breeze_spawnable_on"));
    /** Ground Ars familiars may spawn on naturally in the Aether. */
    public static final TagKey<Block> FAMILIAR_SPAWNABLE_ON =
            TagKey.create(Registries.BLOCK, AlteredAether.id("familiar_spawnable_on"));

    /** Ground nagas may spawn on in the Aether: Aether soil and holystone, as grass and stone in the overworld. */
    public static final TagKey<Block> NAGA_SPAWNABLE_ON =
            TagKey.create(Registries.BLOCK, AlteredAether.id("naga_spawnable_on"));
    /** What Mowzie's lanterns may spawn over in the Aether: soil, leaves and logs, as in the overworld. */
    public static final TagKey<Block> LANTERN_SPAWNABLE_ON =
            TagKey.create(Registries.BLOCK, AlteredAether.id("lantern_spawnable_on"));
    /** Aether biomes where Mowzie's lanterns drift: Skyroot Cathedral, and Deep Aether's Luminescent Forest. */
    public static final TagKey<Biome> HAS_LANTERNS = TagKey.create(Registries.BIOME, AlteredAether.id("has_lanterns"));

    /** Biomes where Tempest storms gather and strike. */
    public static final TagKey<Biome> HAS_STORMS = TagKey.create(Registries.BIOME, AlteredAether.id("has_storms"));
    /**
     * Craggy biomes where zephyrs (and squalls, where the biome lists them) may spawn in midair, since their spires
     * and rifts leave too little flat, sky-open ground for the stock rule.
     */
    public static final TagKey<Biome> MIDAIR_ZEPHYRS = TagKey.create(Registries.BIOME, AlteredAether.id("midair_zephyrs"));
    /** Ground a storm strike may scorch, besides dirt and sand. */
    public static final TagKey<Block> SCORCHABLE = TagKey.create(Registries.BLOCK, AlteredAether.id("scorchable"));

    /** Overworld-metal armour and tools that draw Tempest lightning when worn or carried in the hotbar. */
    public static final TagKey<Item> ATTRACTS_LIGHTNING =
            TagKey.create(Registries.ITEM, AlteredAether.id("attracts_lightning"));
    /** Copper that calls a strike down on a player standing on it in a storm biome without insulating boots. */
    public static final TagKey<Block> CHARGED_COPPER = TagKey.create(Registries.BLOCK, AlteredAether.id("charged_copper"));
    /** Leather and gem boots, the only ones that keep charged copper from calling a strike. */
    public static final TagKey<Item> INSULATING_BOOTS =
            TagKey.create(Registries.ITEM, AlteredAether.id("insulating_boots"));

    /**
     * Create's tag for items that stand upright on belts and depots instead of lying flat; an essence plinth sets them
     * down the same way. Only a tag key, so it needs no Create on the classpath.
     */
    public static final TagKey<Item> UPRIGHT_ON_BELT =
            TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("create", "upright_on_belt"));

    /** Gems an essence capstone takes; any one switches it on. */
    public static final TagKey<Item> CAPSTONE_GEMS = TagKey.create(Registries.ITEM, AlteredAether.id("capstone_gems"));

    /** Food that tames a wild aerwhale. */
    public static final TagKey<Item> AERWHALE_TAMING_FOOD =
            TagKey.create(Registries.ITEM, AlteredAether.id("aerwhale_taming_food"));
    /** Food that breeds tamed aerwhales and speeds up their calves' growth. */
    public static final TagKey<Item> AERWHALE_BREEDING_FOOD =
            TagKey.create(Registries.ITEM, AlteredAether.id("aerwhale_breeding_food"));

    /** Fliers an aercloud doesn't slow or ground (see AercloudDragMixin); they can still stand on one. */
    public static final TagKey<EntityType<?>> IGNORES_AERCLOUD_DRAG =
            TagKey.create(Registries.ENTITY_TYPE, AlteredAether.id("ignores_aercloud_drag"));

    private AATags() {
    }
}
