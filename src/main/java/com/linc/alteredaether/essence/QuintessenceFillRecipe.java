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

import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;
import org.jetbrains.annotations.Nullable;

/**
 * Four Quintessence Phials poured into any empty fluid container that takes a whole bucket: an iron bucket, a Skyroot
 * bucket, another mod's bucket or tank. The container fills through its own fluid handler, so it becomes whatever its
 * mod says a full one is; the phials' bottles come back as their crafting remainder.
 */
public class QuintessenceFillRecipe extends CustomRecipe {
    public static final int PHIALS = 4;
    public static final int AMOUNT = PHIALS * 250;

    public QuintessenceFillRecipe(CraftingBookCategory category) {
        super(category);
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return container(input) != null;
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        ItemStack container = container(input);
        return container == null ? ItemStack.EMPTY : fill(container);
    }

    /** The one empty container among exactly four phials, or null. */
    @Nullable
    private static ItemStack container(CraftingInput input) {
        int phials = 0;
        ItemStack container = null;
        for (int i = 0; i < input.size(); i++) {
            ItemStack stack = input.getItem(i);
            if (stack.isEmpty()) {
                continue;
            }
            if (stack.is(EssenceRegistries.QUINTESSENCE_PHIAL.get())) {
                phials++;
            } else if (container == null) {
                container = stack;
            } else {
                return null;
            }
        }
        return phials == PHIALS && container != null && !fill(container).isEmpty() ? container : null;
    }

    /** {@code empty} (one of it) holding a bucket of quintessence, or empty if it is no empty bucket-sized container. */
    public static ItemStack fill(ItemStack empty) {
        ItemStack one = empty.copyWithCount(1);
        IFluidHandlerItem handler = one.getCapability(Capabilities.FluidHandler.ITEM);
        if (handler == null) {
            return ItemStack.EMPTY;
        }
        for (int tank = 0; tank < handler.getTanks(); tank++) {
            if (!handler.getFluidInTank(tank).isEmpty()) {
                return ItemStack.EMPTY;
            }
        }
        FluidStack bucket = new FluidStack(EssenceRegistries.QUINTESSENCE_FLUID.get(), AMOUNT);
        if (handler.fill(bucket.copy(), IFluidHandler.FluidAction.SIMULATE) != AMOUNT
                || handler.fill(bucket, IFluidHandler.FluidAction.EXECUTE) != AMOUNT) {
            return ItemStack.EMPTY;
        }
        return handler.getContainer();
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= PHIALS + 1;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return EssenceRegistries.QUINTESSENCE_FILL_SERIALIZER.get();
    }
}
