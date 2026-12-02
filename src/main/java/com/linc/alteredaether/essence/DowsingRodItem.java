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

import com.linc.alteredaether.AlteredAether;
import com.linc.alteredaether.config.AAServerConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.TooltipFlag;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.function.Consumer;

/**
 * A forked skyroot Dowsing Rod: held, it glows icy blue when pointed toward the nearest essence source within
 * {@code dowsing_range} blocks, the brighter the straighter it points (fading evenly over 180 degrees to dark when
 * pointed straight away), and shimmers faster the nearer it is. The server keeps the source in the
 * {@code dowsing_target} component; the glow is the item model's {@code altered_aether:glow} ({@link #glow}).
 * Right-clicked on a source, it shows the source's flow, now and at most, above the hotbar for a second.
 */
public class DowsingRodItem extends Item {
    private static final int LOOK_EVERY = 20;

    /** Shows a line above the hotbar for a second; the client sets it, and the server never calls it. */
    public static Consumer<Component> readout = line -> {
    };

    public DowsingRodItem(Properties properties) {
        super(properties);
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        if (!(level instanceof ServerLevel server) || !(entity instanceof LivingEntity holder)
                || (level.getGameTime() + entity.getId()) % LOOK_EVERY != 0) {
            return;
        }
        if (holder.getMainHandItem() != stack && holder.getOffhandItem() != stack) {
            return;
        }
        BlockPos target = EssenceSites.nearest(server, entity.blockPosition(), AAServerConfig.get(AAServerConfig.DOWSING_RANGE))
                .orElse(null);
        if (!Objects.equals(target, stack.get(EssenceRegistries.DOWSING_TARGET.get()))) {
            if (target == null) {
                stack.remove(EssenceRegistries.DOWSING_TARGET.get());
            } else {
                stack.set(EssenceRegistries.DOWSING_TARGET.get(), target);
            }
        }
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        if (!(level.getBlockEntity(context.getClickedPos()) instanceof EssenceOrbBlockEntity orb)) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide) {
            // the client knows the circle and the grade from the orb's update tag
            readout.accept(EssenceOrbBlockEntity.flowReadout(orb.drawn(level.getGameTime()), orb.peakFlow()));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip." + AlteredAether.MOD_ID + ".dowsing_rod")
                .withStyle(ChatFormatting.GRAY));
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || !oldStack.is(newStack.getItem());
    }

    /**
     * How brightly the rod glows, 0 to 1, for {@code holder} at {@code time}: how straight it points at the source,
     * shimmering faster the nearer the source is; 0 with no source. Pointed within {@link #STEADY} of straight at it,
     * it holds steady at full; short of that it never reaches the top step, so the shimmer can't flick it there.
     */
    /** The aim (1 dead on, 0 straight away) from which the glow holds at full, about 15 degrees off. */
    private static final double STEADY = 0.92;
    /** Just under the model step to the brightest glow (5/6). */
    private static final double TOP_STEP = 0.8;

    public static float glow(ItemStack stack, @Nullable LivingEntity holder, long time) {
        BlockPos target = stack.get(EssenceRegistries.DOWSING_TARGET.get());
        if (target == null || holder == null) {
            return 0;
        }
        double dx = target.getX() + 0.5 - holder.getX(), dz = target.getZ() + 0.5 - holder.getZ();
        double distance = Math.sqrt(dx * dx + dz * dz);
        double toward = Math.toDegrees(Math.atan2(-dx, dz));
        double off = Math.abs(Mth.wrapDegrees(toward - holder.getYRot()));
        double aim = distance < 2 ? 1 : 1 - off / 180.0;
        double near = Mth.clamp(1 - distance / AAServerConfig.get(AAServerConfig.DOWSING_RANGE), 0, 1);
        double speed = 0.05 + near * 0.6;
        if (aim >= STEADY) {
            return 1;
        }
        double twitch = 0.8 + 0.2 * Math.sin(time * speed);
        return (float) Mth.clamp(aim * twitch, 0, TOP_STEP);
    }
}
