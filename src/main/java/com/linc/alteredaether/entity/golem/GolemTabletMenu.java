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
import com.linc.alteredaether.block.GolemTabletBlock;
import com.linc.alteredaether.registry.AARegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.network.PacketDistributor;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/**
 * A golem tablet's screen's menu: no slots. On the server it follows the network's priority list and storage and sends
 * them whenever they change (see {@link GolemTabletView}); it takes the player's reordering (and undoing) and has the
 * network sorted to the new order straight away, and keeps the player's picks glowing while it is open, the selected
 * card's among them. It closes when the player walks away or the tablet goes.
 */
public final class GolemTabletMenu extends AbstractContainerMenu implements GolemPickMenu {
    public static final Component TITLE = Component.translatable("container." + AlteredAether.MOD_ID + ".golem_tablet");
    /** How far from the tablet the screen stays open, as a chest's does. */
    private static final double REACH = 8.0;
    /** Ticks between sends while things keep changing. */
    private static final int SEND_INTERVAL = 10;
    /** Ticks between top-ups of the picks' glow while the screen is open. */
    private static final int KEEP_ALIVE = 20;
    /** Ticks after which the list is sent again anyway, so marks that change on their own (in use, stuck) catch up. */
    private static final int REFRESH = 40;
    /** Most reorders (and undos) a screen may send in one tick; more are dropped, and the next send sets it right. */
    private static final int MOVES_PER_TICK = 4;
    /** Most moves kept to undo. */
    private static final int MAX_UNDO = 64;

    private final BlockPos tablet;
    private DyeColor color;
    // server
    @Nullable
    private final ServerPlayer player;
    @Nullable
    private Signature sent;
    // (not Long.MIN_VALUE: now - sentTick would overflow and look recent)
    private long sentTick = Long.MIN_VALUE / 2;
    /** A move changed the list: send it at the next tick, once, however many moves came in. */
    private boolean dirty;
    private long movesTick = Long.MIN_VALUE;
    private int movesThisTick;
    /** The order when the screen opened (its first send), for Revert; null until then. */
    @Nullable
    private List<Long> opening;
    /** This player's moves, to undo on a revert: each block, and the key it stood before (null: the bottom). */
    private final List<Undo> undo = new ArrayList<>();
    // client
    private GolemTabletView.View view = GolemTabletView.View.EMPTY;
    private int received;
    private List<GolemSelections.Pick> picks = List.of();
    /** Client: this player's moves not yet undone or reverted. */
    private int moves;

    private record Undo(List<Long> block, @Nullable Long before) {
    }

    /** What the list sent last was made from; a send is due when any of it differs. */
    private record Signature(java.util.UUID net, int contents, int priority, int version, int loaded,
                             DyeColor color) {
    }

    private GolemTabletMenu(int id, BlockPos tablet, DyeColor color, @Nullable ServerPlayer player) {
        super(AARegistries.GOLEM_TABLET_MENU.get(), id);
        this.tablet = tablet;
        this.color = color;
        this.player = player;
    }

    /**
     * The server's menu for {@code player} at the tablet at {@code tablet}, as {@link #open} makes it (also for tests,
     * where a fake player opens no menu).
     */
    public static GolemTabletMenu server(int id, ServerPlayer player, BlockPos tablet, DyeColor color) {
        return new GolemTabletMenu(id, tablet.immutable(), color, player);
    }

    /** The client's menu, from what {@link #open} wrote. */
    public static GolemTabletMenu fromNetwork(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        return new GolemTabletMenu(id, buf.readBlockPos(), DyeColor.byId(buf.readByte()), null);
    }

    /** Opens the screen of the tablet at {@code pos}, linked to {@code net}, for {@code player}. */
    public static void open(ServerPlayer player, ServerLevel level, BlockPos pos, GolemNetworks.Net net) {
        DyeColor color = net.color();
        BlockPos at = pos.immutable();
        player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new GolemTabletMenu(id, at, color, player), TITLE),
                buf -> {
                    buf.writeBlockPos(at);
                    buf.writeByte(color.getId());
                });
        if (player.containerMenu instanceof GolemTabletMenu menu && menu.tablet.equals(at)) {
            GolemSelections.opened(player, net, level);
            menu.sendPicks(net);
            menu.send(level, true);
        }
    }

    public BlockPos tablet() {
        return tablet;
    }

    /** The network's colour. */
    public DyeColor color() {
        return color;
    }

    // ---------------------------------------------------------------------------------------------------------------
    // Client

    /** Client: the list as last sent. */
    public GolemTabletView.View view() {
        return view;
    }

    /** Client: how many times the list has arrived, so the screen knows to lay it out again. */
    public int received() {
        return received;
    }

    public void receive(GolemPayloads.TabletState payload) {
        view = payload.view();
        color = payload.color();
        received++;
    }

    /** Client: whether this player has moved anything since opening the screen (or reverting), so Revert can undo it. */
    public boolean moved() {
        return moves > 0;
    }

    public List<GolemSelections.Pick> picks() {
        return picks;
    }

    @Override
    public void receivePicks(List<GolemSelections.Pick> picks, int undoable) {
        this.picks = picks;
    }

    /** Client: moves {@code block} to just before {@code before} (null: the bottom), on the server. */
    public void reorder(List<Long> block, @Nullable Long before) {
        moves++;
        PacketDistributor.sendToServer(new GolemPayloads.TabletReorder(containerId, block,
                before == null ? GolemPayloads.TabletReorder.BOTTOM : before));
    }

    /** Client: puts the list back as it was when the screen opened (this player's moves undone). */
    public void revert() {
        moves = 0;
        PacketDistributor.sendToServer(new GolemPayloads.TabletRevert(containerId));
    }

    /** Client: undoes this player's last move, if there is one. Returns whether there was. */
    public boolean undo() {
        if (moves == 0) {
            return false;
        }
        moves--;
        PacketDistributor.sendToServer(new GolemPayloads.TabletUndo(containerId));
        return true;
    }

    /** Client: selects {@code chests} (a card, or its chain: its chest glows while the screen is open); none: drop it. */
    public void select(List<Long> chests) {
        PacketDistributor.sendToServer(new GolemPayloads.TabletSelect(containerId, chests));
    }

    /** Client: picks {@code chests} (a card, or a chain) as well as the selection (Ctrl-click), or drops them. */
    public void togglePick(List<Long> chests) {
        PacketDistributor.sendToServer(new GolemPayloads.ChestPick(containerId, chests));
    }

    // ---------------------------------------------------------------------------------------------------------------
    // Server

    @Nullable
    private GolemNetworks.Net net(ServerLevel level) {
        return GolemNetworks.get(level).netOfTablet(tablet);
    }

    /** Server: what the screen asked to move. */
    public void serverReorder(List<Long> block, @Nullable Long before) {
        if (player == null || !(player.level() instanceof ServerLevel level) || !moveAllowed(level)) {
            return;
        }
        GolemNetworks networks = GolemNetworks.get(level);
        GolemNetworks.Net net = net(level);
        if (net == null || block.isEmpty()) {
            return;
        }
        List<Long> order = GolemTablets.order(level, networks, net);
        int at = order.indexOf(block.getFirst());
        Long was = null;
        if (at >= 0) {
            int after = at;
            while (after < order.size() && block.contains(order.get(after))) {
                after++;
            }
            was = after < order.size() ? order.get(after) : null;
        }
        if (networks.reorder(net, block, before)) {
            undo.add(new Undo(List.copyOf(block), was));
            if (undo.size() > MAX_UNDO) {
                undo.removeFirst();
            }
            GolemSorter.requestFullSort(level, net);
            dirty = true;
        }
    }

    /**
     * Server: the list put back as it was when the screen opened, and the network sorted to it. (Whatever anyone moved
     * since goes back too: the order is the one this player saw.) Chests linked since stay where they are, above.
     */
    public void serverRevert() {
        if (player == null || !(player.level() instanceof ServerLevel level)) {
            return;
        }
        GolemNetworks networks = GolemNetworks.get(level);
        GolemNetworks.Net net = net(level);
        if (net == null) {
            return;
        }
        if (opening != null && (!undo.isEmpty() || !opening.equals(GolemTablets.order(level, networks, net)))) {
            // the opening order, with anything linked since kept at the top as it is now
            List<Long> restored = new ArrayList<>();
            for (Long key : net.priority()) {
                if (!opening.contains(key)) {
                    restored.add(key);
                }
            }
            for (Long key : opening) {
                if (net.priority().contains(key)) {
                    restored.add(key);
                }
            }
            networks.setPriority(net, restored);
            undo.clear();
            GolemSorter.requestFullSort(level, net);
        }
        dirty = true;
    }

    /** Server: this player's last move undone, and the network sorted back to the order before it. */
    public void serverUndo() {
        if (player == null || !(player.level() instanceof ServerLevel level) || undo.isEmpty() || !moveAllowed(level)) {
            return;
        }
        GolemNetworks.Net net = net(level);
        if (net == null) {
            return;
        }
        Undo last = undo.removeLast();
        if (GolemNetworks.get(level).reorder(net, last.block(), last.before())) {
            GolemSorter.requestFullSort(level, net);
        }
        dirty = true;
    }

    /** Server: what the screen selected (none: the selection dropped). */
    public void serverSelect(List<Long> chests) {
        if (player == null || !(player.level() instanceof ServerLevel level)) {
            return;
        }
        GolemNetworks.Net net = net(level);
        if (net == null) {
            return;
        }
        if (chests.isEmpty()) {
            GolemSelections.deselect(player, net, level);
        } else {
            GolemSelections.select(player, net, level, chests, icon(level, net, chests));
        }
        sendPicks(net);
    }

    @Override
    public void pickChests(List<Long> chests) {
        if (player == null || !(player.level() instanceof ServerLevel level)) {
            return;
        }
        GolemNetworks.Net net = net(level);
        if (net == null) {
            return;
        }
        GolemSelections.toggleChests(player, net, level, chests, icon(level, net, chests));
        sendPicks(net);
    }

    /** The block to show storage picked from the tablet by: its first card's. */
    private static ItemStack icon(ServerLevel level, GolemNetworks.Net net, List<Long> chests) {
        for (BlockPos pos : net.links()) {
            if (level.isLoaded(pos) && GolemStorage.inventoryKey(level, pos) == chests.getFirst()) {
                return new ItemStack(level.getBlockState(pos).getBlock().asItem());
            }
        }
        return new ItemStack(Items.CHEST);
    }

    private void sendPicks(GolemNetworks.Net net) {
        if (player != null) {
            PacketDistributor.sendToPlayer(player, GolemPayloads.Picks.of(containerId,
                    GolemSelections.picks(player, net.id)));
        }
    }

    /** Whether another move may come in this tick (a held key repeats, a client may send more). */
    private boolean moveAllowed(ServerLevel level) {
        long now = level.getGameTime();
        if (now != movesTick) {
            movesTick = now;
            movesThisTick = 0;
        }
        return ++movesThisTick <= MOVES_PER_TICK;
    }

    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        if (player != null && player.level() instanceof ServerLevel level) {
            send(level, dirty);
            dirty = false;
            GolemNetworks.Net net = level.getGameTime() % KEEP_ALIVE == 0 ? net(level) : null;
            if (net != null) {
                GolemSelections.keepAlive(player, net, level);
            }
        }
    }

    /** Closed: the selection stops being one, and its chest glows out its last half minute. */
    @Override
    public void removed(Player who) {
        super.removed(who);
        if (player != null && player.level() instanceof ServerLevel level) {
            GolemNetworks.Net net = net(level);
            if (net != null) {
                GolemSelections.unselect(player, net, level);
            }
        }
    }

    /** Sends the list if it (or the storage behind it) changed since the last send, at most every few ticks. */
    void send(ServerLevel level, boolean force) {
        if (player == null) {
            return;
        }
        GolemNetworks.Net net = net(level);
        if (net == null) {
            return;
        }
        long now = level.getGameTime();
        if (!force && now - sentTick < SEND_INTERVAL) {
            return;
        }
        int loaded = 0;
        for (BlockPos pos : net.links()) {
            loaded += level.isLoaded(pos) ? 1 : 0;
        }
        Signature signature = new Signature(net.id, GolemSorter.contentsVersion(level, net.id), net.priorityVersion(),
                net.version(), loaded, net.color());
        if (!force && signature.equals(sent) && now - sentTick < REFRESH) {
            return;
        }
        sent = signature;
        if (opening == null) {
            opening = List.copyOf(GolemTablets.order(level, GolemNetworks.get(level), net));
        }
        sentTick = now;
        color = net.color();
        PacketDistributor.sendToPlayer(player, new GolemPayloads.TabletState(containerId, net.color(),
                GolemTabletView.build(level, GolemNetworks.get(level), net)));
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        if (this.player == null) {
            return true;
        }
        if (!(player.level() instanceof ServerLevel level) || !(level.getBlockState(tablet).getBlock() instanceof GolemTabletBlock)
                || net(level) == null) {
            return false;
        }
        return player.distanceToSqr(tablet.getX() + 0.5, tablet.getY() + 0.5, tablet.getZ() + 0.5) <= REACH * REACH;
    }
}
