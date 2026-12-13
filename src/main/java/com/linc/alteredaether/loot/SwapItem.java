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
package com.linc.alteredaether.loot;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;

/**
 * Swaps one item for another in whatever its conditions pick, keeping each stack's count: another mod's loot that
 * should follow one of our reworks, without replacing that mod's tables. With the gravitite rework, Integrated
 * Aether's trial spawners give enchanted gravitite ingots instead of blocks (worth nine each, and paid out again for
 * every player).
 */
public final class SwapItem extends LootModifier {
    public static final MapCodec<SwapItem> CODEC = RecordCodecBuilder.mapCodec(i -> codecStart(i).and(i.group(
            BuiltInRegistries.ITEM.byNameCodec().fieldOf("from").forGetter(m -> m.from),
            BuiltInRegistries.ITEM.byNameCodec().fieldOf("to").forGetter(m -> m.to)
    )).apply(i, SwapItem::new));

    private final Item from;
    private final Item to;

    public SwapItem(LootItemCondition[] conditions, Item from, Item to) {
        super(conditions);
        this.from = from;
        this.to = to;
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext context) {
        for (int i = 0; i < loot.size(); i++) {
            ItemStack stack = loot.get(i);
            if (stack.is(from)) {
                loot.set(i, new ItemStack(to, stack.getCount()));
            }
        }
        return loot;
    }

    @Override
    public MapCodec<? extends IGlobalLootModifier> codec() {
        return CODEC;
    }
}
