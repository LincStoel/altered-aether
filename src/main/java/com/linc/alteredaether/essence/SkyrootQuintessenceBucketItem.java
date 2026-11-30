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

import com.aetherteam.aether.item.AetherItems;
import com.aetherteam.aether.item.miscellaneous.bucket.SkyrootBucketItem;
import com.linc.alteredaether.AlteredAether;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.material.Fluid;

import java.util.List;

/**
 * A Skyroot bucket of Liquid Quintessence, as the Aether's Skyroot water bucket is of water. The Skyroot bucket picks
 * the fluid up because it is in {@code aether:allowed_bucket_pickup}, and the Aether swaps the iron Quintessence Bucket
 * it would get for this one through {@link SkyrootBucketItem#REPLACEMENTS} ({@link #register}). Crafting gives the
 * empty Skyroot bucket back, asked for late because the Aether's items may register after ours.
 */
public class SkyrootQuintessenceBucketItem extends SkyrootBucketItem {
    public SkyrootQuintessenceBucketItem(Fluid fluid, Properties properties) {
        super(fluid, properties);
    }

    /** Lets the Skyroot bucket's pickup, and its fluid handler, hand out this bucket. */
    public static void register() {
        SkyrootBucketItem.REPLACEMENTS.put(EssenceRegistries.QUINTESSENCE_BUCKET,
                EssenceRegistries.SKYROOT_QUINTESSENCE_BUCKET);
    }

    @Override
    public boolean hasCraftingRemainingItem(ItemStack stack) {
        return true;
    }

    @Override
    public ItemStack getCraftingRemainingItem(ItemStack stack) {
        return new ItemStack(AetherItems.SKYROOT_BUCKET.get());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip." + AlteredAether.MOD_ID + ".quintessence_bucket")
                .withStyle(ChatFormatting.GRAY));
    }
}
