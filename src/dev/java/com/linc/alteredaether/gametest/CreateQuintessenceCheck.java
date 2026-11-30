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
package com.linc.alteredaether.gametest;

import com.aetherteam.aether.item.AetherItems;
import com.linc.alteredaether.essence.EssenceRegistries;
import com.simibubi.create.content.fluids.spout.FillingBySpout;
import com.simibubi.create.content.fluids.transfer.GenericItemEmptying;
import com.simibubi.create.content.fluids.OpenEndedPipe;
import net.createmod.catnip.data.Pair;
import net.createmod.catnip.math.BlockFace;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

/**
 * Create's spouts and item drains with Liquid Quintessence, as {@link CreateQuintessenceTests} runs it: buckets fill and
 * drain a full bucket (iron or Skyroot), glass bottles fill into phials and phials pour out a quarter bucket each (the
 * filling and emptying recipes, so four phials still make a bucket), and an open pipe end outside the Aether boils
 * it away. Names Create's types,
 * so it is only loaded when Create is.
 */
final class CreateQuintessenceCheck {
    /** Null when all is well, else what went wrong. */
    @Nullable
    static String run(GameTestHelper helper) {
        Level level = helper.getLevel();
        String failure = fill(level, new ItemStack(Items.BUCKET), 1000,
                new ItemStack(EssenceRegistries.QUINTESSENCE_BUCKET.get()));
        if (failure == null) {
            failure = fill(level, new ItemStack(Items.GLASS_BOTTLE), 250,
                    new ItemStack(EssenceRegistries.QUINTESSENCE_PHIAL.get()));
        }
        if (failure == null) {
            failure = drain(level, new ItemStack(EssenceRegistries.QUINTESSENCE_BUCKET.get()), 1000, Items.BUCKET);
        }
        if (failure == null) {
            failure = drain(level, new ItemStack(EssenceRegistries.QUINTESSENCE_PHIAL.get()), 250, Items.GLASS_BOTTLE);
        }
        if (failure == null) {
            failure = fill(level, new ItemStack(AetherItems.SKYROOT_BUCKET.get()), 1000,
                    new ItemStack(EssenceRegistries.SKYROOT_QUINTESSENCE_BUCKET.get()));
        }
        if (failure == null) {
            failure = drain(level, new ItemStack(EssenceRegistries.SKYROOT_QUINTESSENCE_BUCKET.get()), 1000,
                    AetherItems.SKYROOT_BUCKET.get());
        }
        if (failure == null) {
            failure = pipe(helper);
        }
        return failure;
    }

    /** An open pipe end in the overworld boils quintessence away instead of pouring it out (see CreateOpenPipeMixin). */
    @Nullable
    private static String pipe(GameTestHelper helper) {
        BlockPos pipePos = helper.absolutePos(new BlockPos(30, 3, 30));
        OpenEndedPipe pipe = new OpenEndedPipe(new BlockFace(pipePos, Direction.UP));
        pipe.manageSource(helper.getLevel(), null);
        IFluidHandler handler = pipe.provideHandler().getCapability();
        if (handler == null) {
            return "the open pipe has no fluid handler";
        }
        int taken = handler.fill(new FluidStack(EssenceRegistries.QUINTESSENCE_FLUID.get(), 1000),
                IFluidHandler.FluidAction.EXECUTE);
        if (taken != 1000) {
            return "the open pipe took " + taken + " mB of quintessence";
        }
        // its tank is full now: the next fill pours the bucket out, or boils it away
        handler.fill(new FluidStack(EssenceRegistries.QUINTESSENCE_FLUID.get(), 1000),
                IFluidHandler.FluidAction.EXECUTE);
        BlockPos out = pipe.getOutputPos();
        if (!helper.getLevel().getFluidState(out).isEmpty()) {
            return "the open pipe poured " + helper.getLevel().getBlockState(out) + " out in the overworld";
        }
        return null;
    }

    /** A spout over {@code empty} takes {@code amount} mB of quintessence and makes {@code made}. */
    @Nullable
    private static String fill(Level level, ItemStack empty, int amount, ItemStack made) {
        FluidStack offered = new FluidStack(EssenceRegistries.QUINTESSENCE_FLUID.get(), 1000);
        if (!FillingBySpout.canItemBeFilled(level, empty)) {
            return "a spout can't fill " + empty;
        }
        int needed = FillingBySpout.getRequiredAmountForItem(level, empty, offered.copy());
        if (needed != amount) {
            return "a spout wants " + needed + " mB of quintessence for " + empty;
        }
        ItemStack filled = FillingBySpout.fillItem(level, needed, empty.copy(), offered.copy());
        if (!filled.is(made.getItem())) {
            return "a spout filled " + empty + " into " + filled;
        }
        return null;
    }

    /** An item drain pours {@code amount} mB of quintessence out of {@code full}, leaving {@code left}. */
    @Nullable
    private static String drain(Level level, ItemStack full, int amount, Item left) {
        if (!GenericItemEmptying.canItemBeEmptied(level, full)) {
            return "an item drain can't empty " + full;
        }
        Pair<FluidStack, ItemStack> drained = GenericItemEmptying.emptyItem(level, full, false);
        FluidStack fluid = drained.getFirst();
        if (!fluid.is(EssenceRegistries.QUINTESSENCE_FLUID.get()) || fluid.getAmount() != amount
                || !drained.getSecond().is(left)) {
            return "draining " + full + " gave " + fluid.getAmount() + " mB of " + fluid.getHoverName().getString()
                    + " and " + drained.getSecond();
        }
        return null;
    }

    private CreateQuintessenceCheck() {
    }
}
