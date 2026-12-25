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

import com.linc.alteredaether.AlteredAether;
import com.linc.alteredaether.compat.CreateCompat;
import com.linc.alteredaether.compat.CreateFunnels;
import com.linc.alteredaether.compat.CreatePlacards;
import com.linc.alteredaether.compat.CreateVaults;
import com.linc.alteredaether.compat.SupplementariesShelves;
import com.linc.alteredaether.config.AACommonConfig;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.CompoundContainer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.CrafterBlockEntity;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.phys.AABB;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.wrapper.InvWrapper;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Which blocks a golem can link and how it may use them, and the small facts about storage the network needs: the
 * other half of a double chest, whether a player has it open, what is pinned to it.
 */
public final class GolemStorage {
    /** Blocks the golem only empties, never fills: hoppers, depots. */
    public static final TagKey<Block> EMPTY_ONLY = TagKey.create(Registries.BLOCK, AlteredAether.id("golem_empty_only"));
    /** Blocks that can't be linked: machines and every inventory that isn't storage. */
    public static final TagKey<Block> BLACKLIST = TagKey.create(Registries.BLOCK, AlteredAether.id("golem_link_blacklist"));
    /** Storage that may be linked whatever else says it can't, for pack makers. */
    public static final TagKey<Block> LINKABLE = TagKey.create(Registries.BLOCK, AlteredAether.id("golem_linkable"));
    /** What a golem's head may be. */
    public static final TagKey<Block> HEADS = TagKey.create(Registries.BLOCK, AlteredAether.id("golem_heads"));
    /** Storage for the odds and ends first of all: Quark's crates. */
    public static final TagKey<Block> MISC_STORAGE = TagKey.create(Registries.BLOCK, AlteredAether.id("golem_misc_storage"));
    /** Bulk storage (drawers) that slot sizes alone don't give away. */
    public static final TagKey<Block> BULK = TagKey.create(Registries.BLOCK, AlteredAether.id("golem_bulk"));
    /** Compacting drawers: their slots are tiers of one pool. */
    public static final TagKey<Block> BULK_POOLED = TagKey.create(Registries.BLOCK, AlteredAether.id("golem_bulk_pooled"));

    /** The most slots bulk storage has (four drawers and a void upgrade's slot). */
    private static final int BULK_SLOTS = 5;
    /** The fewest items each slot of bulk storage holds. */
    private static final int BULK_LIMIT = 256;

    public enum Role {
        /** Filled and emptied. */
        STORAGE,
        /** Only emptied. */
        SOURCE,
        /** Drawers: each slot holds lots of one item. */
        BULK,
        /** Compacting drawers: only filled. */
        POOLED,
        /** Crates: the odds and ends go here first. */
        MISC,
        /** A brass funnel into a machine: only filled, with what its filter lets through. */
        SINK,
        /** Can't be linked. */
        NONE;

        /** Whether the golem puts items into it. */
        public boolean fills() {
            return this == STORAGE || this == BULK || this == POOLED || this == MISC;
        }
    }

    private GolemStorage() {
    }

    /** The block's inventory as the golem uses it: a brass funnel's is the block it feeds, insert-only and filtered. */
    @Nullable
    public static IItemHandler handler(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (create() && CreateFunnels.isSink(state)) {
            return CreateFunnels.sink(level, pos, state);
        }
        IItemHandler handler = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, null);
        if (handler != null && partner(level, pos) != null) {
            // some mods' double chests (Ars Nouveau's archwood) offer only the half asked: the golem wants both
            Container both = plainContainer(level, pos);
            if (both != null && handler.getSlots() < both.getContainerSize()) {
                return new InvWrapper(both);
            }
        }
        return handler;
    }

    /** Whether the brass funnel at {@code pos} is held shut by redstone. */
    public static boolean sinkShut(Level level, BlockPos pos) {
        return create() && CreateFunnels.powered(level.getBlockState(pos));
    }

    /** How a golem may use the block at {@code pos}; the chunk must be loaded. */
    public static Role role(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        IItemHandler handler = handler(level, pos);
        if (handler != null && create() && CreateFunnels.isSink(state)) {
            return Role.SINK;
        }
        if (handler == null) {
            return Role.NONE;
        }
        if (state.is(LINKABLE)) {
            return storageRole(state, handler);
        }
        if (state.is(EMPTY_ONLY)) {
            return Role.SOURCE;
        }
        if (state.is(BLACKLIST) || isMachine(level.getBlockEntity(pos))) {
            return Role.NONE;
        }
        return storageRole(state, handler);
    }

    private static Role storageRole(BlockState state, IItemHandler handler) {
        if (state.is(BULK_POOLED)) {
            return Role.POOLED;
        }
        if (state.is(BULK) || looksBulk(handler)) {
            return Role.BULK;
        }
        return state.is(MISC_STORAGE) ? Role.MISC : Role.STORAGE;
    }

    /**
     * Whether an inventory is bulk storage by its slots: a few, each holding several stacks (a void upgrade's slot,
     * which takes endlessly and holds nothing, aside).
     */
    private static boolean looksBulk(IItemHandler handler) {
        int slots = handler.getSlots();
        if (slots < 1 || slots > BULK_SLOTS) {
            return false;
        }
        int real = 0;
        for (int slot = 0; slot < slots; slot++) {
            if (voidSlot(handler, slot)) {
                continue;
            }
            if (handler.getSlotLimit(slot) < BULK_LIMIT) {
                return false;
            }
            real++;
        }
        return real > 0;
    }

    /** A drawer's void-upgrade slot: takes anything, endlessly, and holds nothing. */
    public static boolean voidSlot(IItemHandler handler, int slot) {
        return handler.getSlotLimit(slot) == Integer.MAX_VALUE && handler.getStackInSlot(slot).isEmpty();
    }

    /** Whether a drawer is locked to what it holds, as its block state says. */
    public static boolean locked(BlockState state) {
        for (var property : state.getProperties()) {
            if (property.getName().equals("locked") && property.getValueClass() == Boolean.class) {
                return (Boolean) state.getValue(property);
            }
        }
        return false;
    }

    /** Machines no tag names, caught by what their block entity is. Hoppers, being empty-only by tag, come first. */
    private static boolean isMachine(@Nullable BlockEntity be) {
        return be instanceof AbstractFurnaceBlockEntity || be instanceof BrewingStandBlockEntity
                || be instanceof HopperBlockEntity || be instanceof DispenserBlockEntity || be instanceof CrafterBlockEntity;
    }

    /** The other half of a double chest at {@code pos}, or null. */
    @Nullable
    public static BlockPos partner(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof ChestBlock && state.hasProperty(ChestBlock.TYPE)
                && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
            BlockPos other = pos.relative(ChestBlock.getConnectedDirection(state));
            BlockState otherState = level.getBlockState(other);
            if (otherState.is(state.getBlock())) {
                return other;
            }
        }
        return null;
    }

    /**
     * Where storage made of many blocks is linked and keyed: a Create vault at its controller, whichever of its blocks
     * was used. Anything else is itself.
     */
    public static BlockPos canonical(Level level, BlockPos pos) {
        if (create()) {
            BlockPos controller = CreateVaults.controller(level, pos);
            if (controller != null) {
                return controller;
            }
        }
        return pos;
    }

    /** Every block of the inventory at {@code pos}: both halves of a double chest, all of a Create vault, or itself. */
    public static List<BlockPos> members(Level level, BlockPos pos) {
        if (create()) {
            List<BlockPos> vault = CreateVaults.blocks(level, pos);
            if (!vault.isEmpty()) {
                return vault;
            }
        }
        BlockPos other = partner(level, pos);
        return other == null ? List.of(pos) : List.of(pos, other);
    }

    /** The high bits of the key standing for every ender drawer of one frequency: far outside any block position's. */
    public static final long FREQUENCY_KEY = 0x7FF0_0000_0000_0000L;

    /**
     * One number standing for the whole inventory at {@code pos}: a double chest is seen as one, so is a Create vault,
     * and so are ender drawers sharing a frequency.
     */
    public static long inventoryKey(Level level, BlockPos pos) {
        if (create()) {
            BlockPos controller = CreateVaults.controller(level, pos);
            if (controller != null) {
                return controller.asLong();
            }
        }
        String frequency = DrawerFrequency.of(level.getBlockEntity(pos));
        if (frequency != null) {
            // far outside any block position's packing
            return FREQUENCY_KEY | (frequency.hashCode() & 0xFFFF_FFFFL);
        }
        BlockPos other = partner(level, pos);
        return other == null ? pos.asLong() : Math.min(pos.asLong(), other.asLong());
    }

    /** Functional Storage's ender drawers: one inventory per frequency, wherever they stand. Found by reflection. */
    private static final class DrawerFrequency {
        private static final String TILE = "com.buuz135.functionalstorage.block.tile.EnderDrawerTile";
        @Nullable
        private static java.lang.reflect.Method getter;
        private static boolean tried;

        @Nullable
        static String of(@Nullable BlockEntity be) {
            if (be == null || !be.getClass().getName().equals(TILE)) {
                return null;
            }
            if (!tried) {
                tried = true;
                try {
                    getter = be.getClass().getMethod("getFrequency");
                } catch (ReflectiveOperationException | RuntimeException e) {
                    AlteredAether.LOGGER.warn("Functional Storage ender drawers have no frequency to read; each counts alone", e);
                }
            }
            if (getter == null) {
                return null;
            }
            try {
                Object frequency = getter.invoke(be);
                return frequency == null ? null : frequency.toString();
            } catch (ReflectiveOperationException | RuntimeException e) {
                return null;
            }
        }
    }

    /**
     * Whether a vanilla-style container the golem may reorder in place: a chest (single or double), a barrel or a
     * shulker box, whose slots are all alike.
     */
    @Nullable
    public static Container plainContainer(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof ChestBlockEntity && state.getBlock() instanceof ChestBlock chest) {
            return ChestBlock.getContainer(chest, state, level, pos, true);
        }
        if (be instanceof BarrelBlockEntity || be instanceof ShulkerBoxBlockEntity) {
            return (Container) be;
        }
        return null;
    }

    /** Whether a player has the inventory at {@code pos} open, or the lid is up for some other reason. */
    public static boolean inUse(ServerLevel level, BlockPos pos) {
        if (openHere(level, pos)) {
            return true;
        }
        BlockPos other = partner(level, pos);
        return other != null && openHere(level, other);
    }

    private static boolean openHere(ServerLevel level, BlockPos pos) {
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof ChestBlockEntity && ChestBlockEntity.getOpenCount(level, pos) > 0) {
            return true;
        }
        BlockState state = level.getBlockState(pos);
        if (state.hasProperty(BarrelBlock.OPEN) && state.getValue(BarrelBlock.OPEN)) {
            return true;
        }
        if (be instanceof ShulkerBoxBlockEntity shulker
                && shulker.getAnimationStatus() != ShulkerBoxBlockEntity.AnimationStatus.CLOSED) {
            return true;
        }
        if (!(be instanceof Container container)) {
            return false;
        }
        for (ServerPlayer player : level.players()) {
            if (player.containerMenu == player.inventoryMenu
                    || player.distanceToSqr(pos.getCenter()) > 12 * 12) {
                continue;
            }
            for (Slot slot : player.containerMenu.slots) {
                if (slot.container == container
                        || slot.container instanceof CompoundContainer compound && compound.contains(container)) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * What is pinned to an inventory.
     *
     * @param items   the pinned items
     * @param filters the Create filters pinned, standing for everything they let through
     */
    public record Pins(List<ItemStack> items, List<ItemStack> filters) {
        public static final Pins NONE = new Pins(List.of(), List.of());

        public boolean isEmpty() {
            return items.isEmpty() && filters.isEmpty();
        }

        /**
         * Every pin is strict: a pinned inventory takes only its pinned items, not their families, and the golem
         * sends everything else away.
         */
        public boolean strict() {
            return !isEmpty();
        }
    }

    /**
     * What is pinned to the inventory at {@code pos} (any of its blocks): the items in item frames hanging on it
     * (glow or not), on Supplementaries' item shelves and on Create's placards. A Create filter in any of them pins
     * everything it lets through. A brass funnel's pins are its filter.
     */
    public static Pins pins(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (create() && CreateFunnels.isSink(state)) {
            ItemStack filter = CreateFunnels.filter(level, pos);
            return filter.isEmpty() ? Pins.NONE : new Pins(List.of(), List.of(filter));
        }
        List<ItemStack> pins = new ArrayList<>(), filters = new ArrayList<>();
        for (BlockPos member : members(level, pos)) {
            addPins(level, member, pins, filters);
        }
        return pins.isEmpty() && filters.isEmpty() ? Pins.NONE : new Pins(pins, filters);
    }

    /** Pins as the screens last read them, per level and block, with the tick they were read. */
    private static final Map<ResourceKey<Level>, Long2ObjectOpenHashMap<ViewPins>> VIEW_PINS = new HashMap<>();
    /** How long the screens' pins are trusted: item frames and shelves change rarely, and a second late is fine. */
    private static final int VIEW_PINS_TICKS = 20;

    private record ViewPins(Pins pins, long tick) {
    }

    /**
     * {@link #pins} for the screens (the network screen and the tablet), which rebuild their whole view up to twice a
     * second while golems sort: read at most once a second per block, since each read queries item frames round every
     * block of the storage. The sorter itself always reads them fresh.
     */
    public static Pins pinsForView(ServerLevel level, BlockPos pos) {
        Long2ObjectOpenHashMap<ViewPins> cache = VIEW_PINS.computeIfAbsent(level.dimension(),
                key -> new Long2ObjectOpenHashMap<>());
        long now = level.getGameTime();
        ViewPins cached = cache.get(pos.asLong());
        if (cached != null && now - cached.tick() >= 0 && now - cached.tick() < VIEW_PINS_TICKS) {
            return cached.pins();
        }
        if (cache.size() > 4096) {
            cache.clear();
        }
        Pins pins = pins(level, pos);
        cache.put(pos.asLong(), new ViewPins(pins, now));
        return pins;
    }

    /** Forgets the screens' pins when the server stops. */
    public static void clearViewPins() {
        VIEW_PINS.clear();
    }

    private static boolean create() {
        return ModList.get().isLoaded(CreateCompat.MOD) && AACommonConfig.compat(CreateCompat.MOD);
    }

    private static boolean supplementaries() {
        return ModList.get().isLoaded(SupplementariesShelves.MOD) && AACommonConfig.compat(SupplementariesShelves.MOD);
    }

    /** Those of {@code positions} that are pinned storage, for their glow. */
    public static List<BlockPos> strict(ServerLevel level, Collection<BlockPos> positions) {
        List<BlockPos> strict = new ArrayList<>();
        for (BlockPos pos : positions) {
            if (level.isLoaded(pos) && pins(level, pos).strict()) {
                strict.add(pos);
            }
        }
        return strict;
    }

    /** Adds what is pinned to the block at {@code pos}. */
    private static void addPins(ServerLevel level, BlockPos pos, List<ItemStack> pins, List<ItemStack> filters) {
        boolean create = create();
        for (ItemFrame frame : level.getEntitiesOfClass(ItemFrame.class, new AABB(pos).inflate(0.75))) {
            BlockPos attached = frame.getPos().relative(frame.getDirection().getOpposite());
            if (attached.equals(pos) && !frame.getItem().isEmpty()) {
                (create && CreateFunnels.isFilter(frame.getItem()) ? filters : pins).add(frame.getItem());
            }
        }
        if (supplementaries()) {
            for (Direction side : Direction.Plane.HORIZONTAL) {
                ItemStack held = SupplementariesShelves.heldOn(level, pos, side);
                if (!held.isEmpty()) {
                    (create && CreateFunnels.isFilter(held) ? filters : pins).add(held);
                }
            }
        }
        if (create) {
            for (Direction side : Direction.values()) {
                ItemStack held = CreatePlacards.heldOn(level, pos, side);
                if (!held.isEmpty()) {
                    (CreateFunnels.isFilter(held) ? filters : pins).add(held);
                }
            }
        }
    }

    /** Whether {@code pos} is within reach of a golem sitting at {@code home}: {@code range} out, half that up and down. */
    public static boolean inReach(BlockPos home, BlockPos pos, int range) {
        double dx = pos.getX() - home.getX(), dz = pos.getZ() - home.getZ();
        return dx * dx + dz * dz <= (double) range * range && Math.abs(pos.getY() - home.getY()) <= range / 2.0 + 1;
    }

    /** Create's change count for {@code handler} (a vault's), or -1 if it keeps none; see CreateVaults.version. */
    public static long version(IItemHandler handler) {
        return create() ? CreateVaults.version(handler) : -1;
    }

    /** A hash of what the inventory holds, to notice changes. */
    public static int contentHash(IItemHandler handler) {
        int hash = handler.getSlots();
        for (int slot = 0; slot < handler.getSlots(); slot++) {
            ItemStack stack = handler.getStackInSlot(slot);
            hash = hash * 31 + (stack.isEmpty() ? 0 : ItemStack.hashItemAndComponents(stack) * 31 + stack.getCount());
        }
        return hash;
    }
}
