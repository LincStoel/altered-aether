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
package com.linc.alteredaether.entity.golem;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * A golem network's priority list as its tablet's screen shows it: one card for each linked inventory (a double chest
 * is one), first to fill first, with what it holds, how full it is and what is wrong with it; and the chains among
 * them. Storage that isn't loaded keeps its card, greyed, with what was last known of it.
 */
public final class GolemTabletView {
    /** Card flags: holds items that belong elsewhere but found no room; open in someone's hands; pinned; unreachable. */
    public static final int STUCK = 1, IN_USE = 2, STRICT = 4, CUT_OFF = 8;

    private GolemTabletView() {
    }

    /**
     * One inventory.
     *
     * @param key      its inventory key, which the priority list holds
     * @param pos      one of its blocks
     * @param family   the family tidy mode keeps it for (a path), or empty
     * @param pinned   the item it is pinned to, or empty
     * @param pin      that pin itself, an item or a Create filter, or empty
     * @param loaded   whether it is loaded; if not, its name, icon and family are as last seen and the rest unknown
     * @param fill     how full it is, 0 to 1 (slots used, or a drawer's room used)
     * @param flags    {@link #STUCK}, {@link #IN_USE}, {@link #STRICT}, {@link #CUT_OFF}
     * @param contents what it holds, each kind of item once with how many in all
     */
    public record Card(long key, BlockPos pos, Component name, ItemStack icon, String family, String pinned,
                       ItemStack pin, boolean loaded, float fill, int flags, List<ItemStack> contents) {
        public boolean has(int flag) {
            return (flags & flag) != 0;
        }

        static Card decode(RegistryFriendlyByteBuf buf) {
            long key = buf.readLong();
            BlockPos pos = buf.readBlockPos();
            Component name = ComponentSerialization.TRUSTED_STREAM_CODEC.decode(buf);
            ItemStack icon = ItemStack.OPTIONAL_STREAM_CODEC.decode(buf);
            String family = buf.readUtf();
            String pinned = buf.readUtf();
            ItemStack pin = ItemStack.OPTIONAL_STREAM_CODEC.decode(buf);
            boolean loaded = buf.readBoolean();
            float fill = buf.readFloat();
            int flags = buf.readVarInt();
            int n = buf.readVarInt();
            List<ItemStack> contents = new ArrayList<>(n);
            for (int i = 0; i < n; i++) {
                ItemStack stack = ItemStack.OPTIONAL_STREAM_CODEC.decode(buf);
                stack.setCount(buf.readVarInt());
                contents.add(stack);
            }
            return new Card(key, pos, name, icon, family, pinned, pin, loaded, fill, flags, contents);
        }

        void encode(RegistryFriendlyByteBuf buf) {
            buf.writeLong(key);
            buf.writeBlockPos(pos);
            ComponentSerialization.TRUSTED_STREAM_CODEC.encode(buf, name);
            ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, icon);
            buf.writeUtf(family);
            buf.writeUtf(pinned);
            ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, pin);
            buf.writeBoolean(loaded);
            buf.writeFloat(fill);
            buf.writeVarInt(flags);
            buf.writeVarInt(contents.size());
            for (ItemStack stack : contents) {
                // drawers hold far more than a stack: the count goes on its own
                ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, stack.copyWithCount(1));
                buf.writeVarInt(stack.getCount());
            }
        }
    }

    /** The cards in priority order, the chains among them (by key), and the list's version. */
    public record View(List<Card> cards, List<List<Long>> chains, int version) {
        public static final View EMPTY = new View(List.of(), List.of(), -1);

        static View decode(RegistryFriendlyByteBuf buf) {
            int n = buf.readVarInt();
            List<Card> cards = new ArrayList<>(n);
            for (int i = 0; i < n; i++) {
                cards.add(Card.decode(buf));
            }
            int c = buf.readVarInt();
            List<List<Long>> chains = new ArrayList<>(c);
            for (int i = 0; i < c; i++) {
                int m = buf.readVarInt();
                List<Long> chain = new ArrayList<>(m);
                for (int j = 0; j < m; j++) {
                    chain.add(buf.readLong());
                }
                chains.add(List.copyOf(chain));
            }
            return new View(cards, chains, buf.readVarInt());
        }

        void encode(RegistryFriendlyByteBuf buf) {
            buf.writeVarInt(cards.size());
            cards.forEach(card -> card.encode(buf));
            buf.writeVarInt(chains.size());
            for (List<Long> chain : chains) {
                buf.writeVarInt(chain.size());
                chain.forEach(buf::writeLong);
            }
            buf.writeVarInt(version);
        }
    }

    /** {@code net}'s priority list as it stands, its saved order brought up to date. */
    public static View build(ServerLevel level, GolemNetworks networks, GolemNetworks.Net net) {
        GolemTablets.Linked linked = GolemTablets.linked(level, net);
        List<Long> order = GolemTablets.order(level, networks, net);
        List<Card> cards = new ArrayList<>(order.size());
        Set<Long> shown = new HashSet<>();
        for (long key : order) {
            BlockPos pos = linked.blocks().get(key);
            if (pos == null) {
                continue;
            }
            Card card = level.isLoaded(pos) ? loaded(level, networks, net, pos, key) : unloaded(net, pos, key);
            if (card != null) {
                cards.add(card);
                shown.add(key);
            }
        }
        List<List<Long>> chains = new ArrayList<>();
        for (List<Long> chain : net.chains()) {
            List<Long> present = chain.stream().filter(shown::contains).toList();
            if (present.size() >= 2) {
                chains.add(present);
            }
        }
        return new View(cards, chains, net.priorityVersion());
    }

    /** A loaded inventory's card; null for what has no place in the list (a hopper emptied, a machine fed). */
    private static Card loaded(ServerLevel level, GolemNetworks networks, GolemNetworks.Net net, BlockPos pos, long key) {
        GolemStorage.Role role = GolemStorage.role(level, pos);
        if (role == GolemStorage.Role.NONE || role == GolemStorage.Role.SINK || role == GolemStorage.Role.SOURCE) {
            return null;
        }
        GolemNetworkView.Chest chest = GolemNetworkView.chest(level, net, pos, key, role);
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(chest.icon().getItem());
        if (!chest.icon().isEmpty()) {
            networks.rememberIcon(net, key, id.toString());
        }
        int flags = 0;
        if (GolemSorter.stuck(level, net.id, key)) {
            flags |= STUCK;
        }
        if (GolemStorage.inUse(level, pos)) {
            flags |= IN_USE;
        }
        if (!GolemStorage.pinsForView(level, pos).isEmpty()) {
            flags |= STRICT;
        }
        if (!net.reaches(pos) || GolemSorter.cutOffKey(level, net.id, key) || GolemAccess.encased(level, pos)) {
            flags |= CUT_OFF;
        }
        float fill = 0;
        Map<GolemNetworkView.StackKey, Long> held = new LinkedHashMap<>();
        IItemHandler handler = GolemStorage.handler(level, pos);
        if (handler != null && handler.getSlots() > 0) {
            boolean bulk = role == GolemStorage.Role.BULK || role == GolemStorage.Role.POOLED;
            double used = 0;
            for (int slot = 0; slot < handler.getSlots(); slot++) {
                ItemStack stack = handler.getStackInSlot(slot);
                if (stack.isEmpty()) {
                    continue;
                }
                used += bulk ? Math.min(1.0, stack.getCount() / (double) Math.max(1, handler.getSlotLimit(slot))) : 1;
                held.merge(new GolemNetworkView.StackKey(stack), (long) stack.getCount(), Long::sum);
            }
            fill = (float) (used / handler.getSlots());
        }
        List<ItemStack> contents = new ArrayList<>(held.size());
        held.forEach((stackKey, count) -> contents.add(stackKey.stack.copyWithCount((int) Math.min(Integer.MAX_VALUE, count))));
        return new Card(key, pos, chest.name(), chest.icon(), chest.family(), chest.pinned(), chest.pin(), true, fill,
                flags,
                contents);
    }

    /** An unloaded inventory's card, from what was last seen of it. */
    private static Card unloaded(GolemNetworks.Net net, BlockPos pos, long key) {
        String id = net.icons().get(key);
        ResourceLocation location = id == null ? null : ResourceLocation.tryParse(id);
        Item item = location == null ? Items.CHEST : BuiltInRegistries.ITEM.get(location);
        ItemStack icon = new ItemStack(item == Items.AIR ? Items.CHEST : item);
        String family = net.claims().getOrDefault(key, "");
        return new Card(key, pos, icon.getHoverName(), icon, family, "", ItemStack.EMPTY, false, -1, 0, List.of());
    }
}
