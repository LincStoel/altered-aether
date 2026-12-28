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
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import javax.annotation.Nullable;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * What each player has picked out in the Golem Chest Network screen, per network: up to one item for each dye colour,
 * the first in the network's own colour. Each picked item makes the storage holding it glow in its colour for
 * {@link #GLOW_TICKS}, fading; the glow leaves a chest as soon as the item does. Picks last until cleared (kept while
 * the server runs, across closing and reopening the screen, which lights them again), or until the player has opened the
 * storage they light: a chest opened is found, so it leaves the picks ({@link #opened(ServerPlayer, ServerLevel, BlockPos)}).
 */
@EventBusSubscriber(modid = AlteredAether.MOD_ID)
public final class GolemSelections {
    /** The most items picked at once: one for each dye colour. */
    public static final int MAX = DyeColor.values().length;
    public static final int GLOW_TICKS = 600;
    /** The colours after the network's own, in an order that keeps neighbours apart. */
    private static final DyeColor[] ORDER = {DyeColor.RED, DyeColor.LIME, DyeColor.BLUE, DyeColor.YELLOW,
            DyeColor.MAGENTA, DyeColor.CYAN, DyeColor.ORANGE, DyeColor.PURPLE, DyeColor.GREEN, DyeColor.PINK,
            DyeColor.LIGHT_BLUE, DyeColor.BROWN, DyeColor.WHITE, DyeColor.LIGHT_GRAY, DyeColor.GRAY, DyeColor.BLACK};
    /** Ticks between checks of where glowing items are while storage keeps changing. */
    private static final int CHECK_INTERVAL = 5;
    /** The most replaced picks kept to undo, per player and network. */
    public static final int MAX_UNDO = 8;

    private static final Map<UUID, Map<UUID, Selection>> ALL = new HashMap<>();

    private GolemSelections() {
    }

    /**
     * One pick, its colour, and the game tick its glow ends: an item (glowing wherever it is held), or, from a golem
     * tablet, storage itself ({@code chests}, by inventory key: a card, or a whole chain), shown by its block.
     * {@code found} is the storage holding a picked item that the player has opened since picking it: it stays dark.
     */
    public record Pick(ItemStack item, DyeColor color, long glowUntil, List<Long> chests, boolean selected,
                       Set<Long> found) {
        public Pick(ItemStack item, DyeColor color, long glowUntil, List<Long> chests, boolean selected) {
            this(item, color, glowUntil, chests, selected, Set.of());
        }

        public Pick(ItemStack item, DyeColor color, long glowUntil, List<Long> chests) {
            this(item, color, glowUntil, chests, false);
        }

        public Pick(ItemStack item, DyeColor color, long glowUntil) {
            this(item, color, glowUntil, List.of());
        }

        public boolean isChests() {
            return !chests.isEmpty();
        }

        Pick until(long glowUntil) {
            return new Pick(item, color, glowUntil, chests, selected, found);
        }

        Pick selected(boolean selected) {
            return new Pick(item, color, glowUntil, chests, selected, found);
        }

        Pick withChests(List<Long> chests) {
            return new Pick(item, color, glowUntil, List.copyOf(chests), selected, found);
        }

        Pick alsoFound(long key) {
            Set<Long> all = new HashSet<>(found);
            all.add(key);
            return new Pick(item, color, glowUntil, chests, selected, Set.copyOf(all));
        }
    }

    /** A player's picks in one network, and what was last sent of their glow. */
    static final class Selection {
        final UUID net;
        ResourceKey<Level> dimension;
        final List<Pick> picks = new ArrayList<>();
        int checkedVersion = Integer.MIN_VALUE;
        long checkedTick = Long.MIN_VALUE;
        boolean dirty = true;
        /** The tablet topped the glow up: re-send where it last was, with the new time, without looking again. */
        boolean extended;
        List<List<BlockPos>> sent = List.of();
        /** The picks as they were before each {@link #replace} (Clear, JEI's "+"), latest first, for Ctrl+Z. */
        final Deque<List<Pick>> undo = new ArrayDeque<>();

        Selection(UUID net, ResourceKey<Level> dimension) {
            this.net = net;
            this.dimension = dimension;
        }

        boolean glowing(long now) {
            for (Pick pick : picks) {
                if (pick.glowUntil() > now) {
                    return true;
                }
            }
            return false;
        }
    }

    /** {@code player}'s picks in {@code net}. */
    public static List<Pick> picks(ServerPlayer player, UUID net) {
        Map<UUID, Selection> byNet = ALL.get(player.getUUID());
        Selection selection = byNet == null ? null : byNet.get(net);
        return selection == null ? List.of() : List.copyOf(selection.picks);
    }

    private static Selection selection(ServerPlayer player, GolemNetworks.Net net, ServerLevel level) {
        Selection selection = ALL.computeIfAbsent(player.getUUID(), k -> new HashMap<>())
                .computeIfAbsent(net.id, id -> new Selection(id, level.dimension()));
        selection.dimension = level.dimension();
        return selection;
    }

    /** The screen was opened: every pick glows again for the full time. */
    static void opened(ServerPlayer player, GolemNetworks.Net net, ServerLevel level) {
        Selection selection = selection(player, net, level);
        long until = level.getGameTime() + GLOW_TICKS;
        selection.picks.replaceAll(pick -> pick.until(until));
        selection.dirty = true;
    }

    /** Picks {@code item}, or drops it if it was picked. Returns false if it couldn't be picked: all colours taken. */
    public static boolean toggle(ServerPlayer player, GolemNetworks.Net net, ServerLevel level, ItemStack item) {
        Selection selection = selection(player, net, level);
        for (Iterator<Pick> it = selection.picks.iterator(); it.hasNext(); ) {
            Pick pick = it.next();
            if (!pick.isChests() && ItemStack.isSameItemSameComponents(pick.item(), item)) {
                it.remove();
                selection.dirty = true;
                return true;
            }
        }
        if (selection.picks.size() >= MAX || item.isEmpty()) {
            return false;
        }
        add(selection, net, item, level.getGameTime() + GLOW_TICKS);
        selection.dirty = true;
        return true;
    }

    /**
     * Picks storage from a golem tablet ({@code chests}, by inventory key, shown as {@code icon}), or drops it if it
     * was picked. Returns false if it couldn't be picked: all colours taken.
     */
    public static boolean toggleChests(ServerPlayer player, GolemNetworks.Net net, ServerLevel level, List<Long> chests,
                                       ItemStack icon) {
        Selection selection = selection(player, net, level);
        Set<Long> wanted = Set.copyOf(chests);
        if (selection.picks.removeIf(pick -> pick.isChests() && Set.copyOf(pick.chests()).equals(wanted))) {
            selection.dirty = true;
            return true;
        }
        // what is left of a chain some of whose chests were opened: the whole chain takes its place
        if (selection.picks.removeIf(pick -> pick.isChests() && wanted.containsAll(pick.chests()))) {
            selection.dirty = true;
        }
        if (selection.picks.size() >= MAX || chests.isEmpty()) {
            return false;
        }
        Set<DyeColor> taken = new LinkedHashSet<>();
        selection.picks.forEach(pick -> taken.add(pick.color()));
        selection.picks.add(new Pick(icon.copyWithCount(1), firstFree(net.color(), taken),
                level.getGameTime() + GLOW_TICKS, List.copyOf(chests)));
        selection.dirty = true;
        return true;
    }

    /**
     * Selects storage on a golem tablet ({@code chests}, by inventory key: a card, or its chain): the one pick the
     * tablet's shortcuts act on, glowing while the tablet is open. It replaces the previous selection; storage already
     * picked (Ctrl-click) becomes the selection in its own colour. Returns false if it couldn't be picked: all colours
     * taken.
     */
    public static boolean select(ServerPlayer player, GolemNetworks.Net net, ServerLevel level, List<Long> chests,
                                 ItemStack icon) {
        if (chests.isEmpty()) {
            return false;
        }
        Selection selection = selection(player, net, level);
        Set<Long> wanted = Set.copyOf(chests);
        selection.picks.removeIf(pick -> pick.selected() && !Set.copyOf(pick.chests()).equals(wanted));
        long until = level.getGameTime() + GLOW_TICKS;
        selection.dirty = true;
        for (int i = 0; i < selection.picks.size(); i++) {
            Pick pick = selection.picks.get(i);
            // all of it, or what is left of a chain some of whose chests were opened
            if (pick.isChests() && wanted.containsAll(pick.chests())) {
                selection.picks.set(i, pick.withChests(chests).selected(true).until(until));
                return true;
            }
        }
        if (selection.picks.size() >= MAX) {
            return false;
        }
        Set<DyeColor> taken = new LinkedHashSet<>();
        selection.picks.forEach(pick -> taken.add(pick.color()));
        selection.picks.add(new Pick(icon.copyWithCount(1), firstFree(net.color(), taken), until, List.copyOf(chests),
                true));
        return true;
    }

    /** Drops the tablet's selection, glow and all. */
    public static void deselect(ServerPlayer player, GolemNetworks.Net net, ServerLevel level) {
        Selection selection = selection(player, net, level);
        if (selection.picks.removeIf(Pick::selected)) {
            selection.dirty = true;
        }
    }

    /**
     * The tablet is still open: every pick keeps glowing at full strength (the glow fades over its whole time, so it is
     * topped up), and fades out in its own time once the tablet closes.
     */
    public static void keepAlive(ServerPlayer player, GolemNetworks.Net net, ServerLevel level) {
        Selection selection = selection(player, net, level);
        if (selection.picks.isEmpty()) {
            return;
        }
        long until = level.getGameTime() + GLOW_TICKS;
        selection.picks.replaceAll(pick -> pick.until(until));
        selection.extended = true;
    }

    /** The tablet closed: its selection stays picked, glowing out its time, but is no longer the selection. */
    public static void unselect(ServerPlayer player, GolemNetworks.Net net, ServerLevel level) {
        Selection selection = selection(player, net, level);
        if (selection.picks.stream().anyMatch(Pick::selected)) {
            selection.picks.replaceAll(pick -> pick.selected(false));
            selection.dirty = true;
        }
    }

    static void clear(ServerPlayer player, GolemNetworks.Net net, ServerLevel level) {
        Selection selection = selection(player, net, level);
        selection.picks.clear();
        selection.dirty = true;
    }

    /**
     * Replaces the picks with {@code items} (the first {@link #MAX} different ones). The picks as they were are kept
     * for {@link #undoReplace}, if there were any and they differ.
     */
    public static void replace(ServerPlayer player, GolemNetworks.Net net, ServerLevel level, List<ItemStack> items) {
        Selection selection = selection(player, net, level);
        List<Pick> before = List.copyOf(selection.picks);
        selection.picks.clear();
        long until = level.getGameTime() + GLOW_TICKS;
        for (ItemStack item : items) {
            if (selection.picks.size() >= MAX) {
                break;
            }
            if (!item.isEmpty() && selection.picks.stream().noneMatch(p -> ItemStack.isSameItemSameComponents(p.item(), item))) {
                add(selection, net, item, until);
            }
        }
        if (!before.isEmpty() && !same(before, selection.picks)) {
            selection.undo.addFirst(before);
            while (selection.undo.size() > MAX_UNDO) {
                selection.undo.removeLast();
            }
        }
        selection.dirty = true;
    }

    /**
     * Puts back the picks as they were before the last {@link #replace}: their colours, storage picked on a tablet
     * and all, glowing again. Anything picked or dropped since is overwritten. Returns false if there was nothing to
     * undo.
     */
    public static boolean undoReplace(ServerPlayer player, GolemNetworks.Net net, ServerLevel level) {
        Selection selection = selection(player, net, level);
        List<Pick> previous = selection.undo.pollFirst();
        if (previous == null) {
            return false;
        }
        long until = level.getGameTime() + GLOW_TICKS;
        selection.picks.clear();
        previous.forEach(pick -> selection.picks.add(pick.selected(false).until(until)));
        selection.dirty = true;
        return true;
    }

    /** How many replaces {@code player} can undo in {@code net}. */
    public static int undoable(ServerPlayer player, UUID net) {
        Map<UUID, Selection> byNet = ALL.get(player.getUUID());
        Selection selection = byNet == null ? null : byNet.get(net);
        return selection == null ? 0 : selection.undo.size();
    }

    /** Whether two lists of picks pick the same things, in the same order. */
    private static boolean same(List<Pick> a, List<Pick> b) {
        if (a.size() != b.size()) {
            return false;
        }
        for (int i = 0; i < a.size(); i++) {
            Pick x = a.get(i), y = b.get(i);
            if (!x.chests().equals(y.chests()) || !ItemStack.isSameItemSameComponents(x.item(), y.item())) {
                return false;
            }
        }
        return true;
    }

    private static void add(Selection selection, GolemNetworks.Net net, ItemStack item, long until) {
        Set<DyeColor> taken = new LinkedHashSet<>();
        selection.picks.forEach(pick -> taken.add(pick.color()));
        selection.picks.add(new Pick(item.copyWithCount(1), firstFree(net.color(), taken), until));
    }

    /** The first colour not taken: the network's own, then {@link #ORDER}. */
    public static DyeColor firstFree(DyeColor own, Set<DyeColor> taken) {
        if (!taken.contains(own)) {
            return own;
        }
        for (DyeColor color : ORDER) {
            if (color != own && !taken.contains(color)) {
                return color;
            }
        }
        return own;
    }

    /** The block a player just used, for the menu it may open: both come within one call, on the server thread. */
    private record Used(UUID player, BlockPos pos, long tick) {
    }

    @Nullable
    private static Used used;

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onUseBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        // crouching with something in hand uses that (a backpack, say) rather than the block
        boolean usesItem = player.isSecondaryUseActive()
                && !(player.getMainHandItem().isEmpty() && player.getOffhandItem().isEmpty());
        used = usesItem ? null : new Used(player.getUUID(), event.getPos().immutable(), player.level().getGameTime());
    }

    @SubscribeEvent
    public static void onContainerOpen(PlayerContainerEvent.Open event) {
        Used from = used;
        used = null;
        if (from != null && event.getEntity() instanceof ServerPlayer player && player.level() instanceof ServerLevel level
                && from.player().equals(player.getUUID()) && from.tick() == level.getGameTime()) {
            opened(player, level, from.pos());
        }
    }

    /**
     * {@code player} opened the storage at {@code pos}: it leaves their picks and stops glowing. Storage picked itself
     * is dropped (from a chain, just that chest); a picked item goes on lighting the other chests holding it, and is
     * dropped once they have opened them all.
     */
    private static void opened(ServerPlayer player, ServerLevel level, BlockPos pos) {
        Map<UUID, Selection> byNet = ALL.get(player.getUUID());
        if (byNet == null) {
            return;
        }
        long key = GolemStorage.inventoryKey(level, pos);
        for (Selection selection : byNet.values()) {
            if (selection.picks.isEmpty() || !selection.dimension.equals(level.dimension())) {
                continue;
            }
            GolemNetworks.Net net = GolemNetworks.get(level).net(selection.net);
            if (net == null) {
                continue;
            }
            List<ItemStack> items = selection.picks.stream().filter(pick -> !pick.isChests()).map(Pick::item).toList();
            List<List<BlockPos>> held = GolemNetworkView.holding(level, net, items);
            List<Pick> left = new ArrayList<>(selection.picks.size());
            boolean changed = false;
            int next = 0;
            for (Pick pick : selection.picks) {
                if (pick.isChests()) {
                    List<Long> chests = pick.chests().stream().filter(chest -> chest != key).toList();
                    changed |= chests.size() != pick.chests().size();
                    if (!chests.isEmpty()) {
                        left.add(pick.withChests(chests));
                    }
                    continue;
                }
                List<BlockPos> where = notFound(level, held.get(next++), pick);
                Pick after = pick.alsoFound(key);
                List<BlockPos> rest = notFound(level, where, after);
                if (rest.size() == where.size()) {
                    left.add(pick);
                    continue;
                }
                changed = true;
                if (!rest.isEmpty()) {
                    left.add(after);
                }
            }
            if (changed) {
                selection.picks.clear();
                selection.picks.addAll(left);
                selection.dirty = true;
            }
        }
    }

    /** {@code blocks} less those of storage {@code pick}'s player has opened since picking it. */
    private static List<BlockPos> notFound(ServerLevel level, List<BlockPos> blocks, Pick pick) {
        return pick.found().isEmpty() ? blocks : blocks.stream()
                .filter(pos -> !pick.found().contains(GolemStorage.inventoryKey(level, pos))).toList();
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (ALL.isEmpty()) {
            return;
        }
        MinecraftServer server = event.getServer();
        for (Iterator<Map.Entry<UUID, Map<UUID, Selection>>> players = ALL.entrySet().iterator(); players.hasNext(); ) {
            Map.Entry<UUID, Map<UUID, Selection>> entry = players.next();
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            if (player == null) {
                continue;
            }
            for (Selection selection : entry.getValue().values()) {
                update(server, player, selection);
            }
        }
    }

    /** Sends where each glowing pick is now, if that changed. */
    private static void update(MinecraftServer server, ServerPlayer player, Selection selection) {
        ServerLevel level = server.getLevel(selection.dimension);
        if (level == null) {
            return;
        }
        long now = level.getGameTime();
        boolean glowing = selection.glowing(now);
        if (!glowing && !selection.dirty) {
            return;
        }
        if (selection.extended && !selection.dirty && selection.sent.size() == selection.picks.size()) {
            // only the time moved on: where the picks glow is as last sent unless the storage changed (below)
            selection.extended = false;
            sendGlow(player, selection, selection.sent, now);
        }
        GolemNetworks.Net net = GolemNetworks.get(level).net(selection.net);
        int version = net == null ? -1 : GolemSorter.contentsVersion(level, net.id);
        boolean due = selection.dirty || version != selection.checkedVersion && now - selection.checkedTick >= CHECK_INTERVAL;
        if (!due) {
            return;
        }
        selection.checkedVersion = version;
        selection.checkedTick = now;
        boolean forced = selection.dirty;
        selection.dirty = false;
        List<ItemStack> items = new ArrayList<>();
        for (Pick pick : selection.picks) {
            if (!pick.isChests()) {
                items.add(pick.item());
            }
        }
        boolean here = net != null && player.level().dimension().equals(selection.dimension);
        List<List<BlockPos>> held = here ? GolemNetworkView.holding(level, net, items) : emptyLists(items.size());
        // storage picked from a tablet glows itself, every block of it
        List<List<BlockPos>> where = new ArrayList<>(selection.picks.size());
        int next = 0;
        for (Pick pick : selection.picks) {
            where.add(pick.isChests() ? (here ? blocksOf(level, net, pick.chests()) : List.of())
                    : notFound(level, held.get(next++), pick));
        }
        if (!forced && where.equals(selection.sent)) {
            return;
        }
        selection.sent = where;
        selection.extended = false;
        sendGlow(player, selection, where, now);
    }

    private static void sendGlow(ServerPlayer player, Selection selection, List<List<BlockPos>> where, long now) {
        List<GolemPayloads.SelectionGlow.Lit> lit = new ArrayList<>();
        for (int i = 0; i < selection.picks.size(); i++) {
            Pick pick = selection.picks.get(i);
            int left = (int) Math.max(0, pick.glowUntil() - now);
            if (left > 0 && !where.get(i).isEmpty()) {
                lit.add(new GolemPayloads.SelectionGlow.Lit(pick.color(), left, where.get(i)));
            }
        }
        PacketDistributor.sendToPlayer(player, new GolemPayloads.SelectionGlow(selection.net, lit));
    }

    /** Every linked block of the inventories {@code keys} name. */
    private static List<BlockPos> blocksOf(ServerLevel level, GolemNetworks.Net net, List<Long> keys) {
        Set<Long> wanted = Set.copyOf(keys);
        List<BlockPos> out = new ArrayList<>();
        for (BlockPos pos : net.links()) {
            long key = level.isLoaded(pos) ? GolemStorage.inventoryKey(level, pos) : pos.asLong();
            if (wanted.contains(key) || wanted.contains(pos.asLong())) {
                out.add(pos);
            }
        }
        return out;
    }

    private static List<List<BlockPos>> emptyLists(int n) {
        List<List<BlockPos>> lists = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            lists.add(List.of());
        }
        return lists;
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        ALL.clear();
        used = null;
        GolemStorage.clearViewPins();
    }
}
