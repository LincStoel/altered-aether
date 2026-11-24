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
import java.util.Objects;

/**
 * A golem tablet's screen's menu: no slots. On the server it follows the network's priority list and storage and sends
 * them whenever they change (see {@link GolemTabletView}); it takes the player's reordering, sorts the network once
 * when the screen closes if they changed anything, and works out how much that sort would move as they go. It closes
 * when the player walks away or the tablet goes.
 */
public final class GolemTabletMenu extends AbstractContainerMenu implements GolemPickMenu {
    public static final Component TITLE = Component.translatable("container." + AlteredAether.MOD_ID + ".golem_tablet");
    /** How far from the tablet the screen stays open, as a chest's does. */
    private static final double REACH = 8.0;
    /** Ticks between sends while things keep changing. */
    private static final int SEND_INTERVAL = 10;
    /** Ticks after the last reorder before the sort it would make is worked out. */
    private static final int PREVIEW_DELAY = 10;
    /** What the preview says while the sort hasn't been worked out, or there is nothing to preview. */
    public static final int PREVIEW_PENDING = -2, PREVIEW_UNKNOWN = -1, PREVIEW_NONE = -3;

    private final BlockPos tablet;
    private DyeColor color;
    // server
    @Nullable
    private final ServerPlayer player;
    private long sentSignature = Long.MIN_VALUE;
    private long sentTick = Long.MIN_VALUE;
    /** This player's moves, to undo on a revert: each block, and the key it stood before (null: the bottom). */
    private final List<Undo> undo = new ArrayList<>();
    private boolean dirty;
    private long previewDue = -1;
    // client
    private GolemTabletView.View view = GolemTabletView.View.EMPTY;
    private int received;
    private List<GolemSelections.Pick> picks = List.of();
    private int preview = PREVIEW_NONE;

    private record Undo(List<Long> block, @Nullable Long before) {
    }

    private GolemTabletMenu(int id, BlockPos tablet, DyeColor color, @Nullable ServerPlayer player) {
        super(AARegistries.GOLEM_TABLET_MENU.get(), id);
        this.tablet = tablet;
        this.color = color;
        this.player = player;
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

    /** Client: how many stacks closing the screen would move (or one of the PREVIEW_ values). */
    public int preview() {
        return preview;
    }

    public void receive(GolemPayloads.TabletPreview payload) {
        preview = payload.moves();
    }

    public List<GolemSelections.Pick> picks() {
        return picks;
    }

    @Override
    public void receivePicks(List<GolemSelections.Pick> picks) {
        this.picks = picks;
    }

    /** Client: moves {@code block} to just before {@code before} (null: the bottom), on the server. */
    public void reorder(List<Long> block, @Nullable Long before) {
        preview = PREVIEW_PENDING;
        PacketDistributor.sendToServer(new GolemPayloads.TabletReorder(containerId, block,
                before == null ? GolemPayloads.TabletReorder.BOTTOM : before));
    }

    /** Client: puts the list back as it was when the screen opened (this player's moves undone). */
    public void revert() {
        PacketDistributor.sendToServer(new GolemPayloads.TabletRevert(containerId));
    }

    /** Client: picks {@code chests} (a card, or a chain), or drops them if picked. */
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
    void serverReorder(List<Long> block, @Nullable Long before) {
        if (player == null || !(player.level() instanceof ServerLevel level)) {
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
            dirty = true;
            previewDue = level.getGameTime() + PREVIEW_DELAY;
            send(level, true);
        }
    }

    /** Server: this player's moves undone, newest first; nothing is sorted on their account any more. */
    void serverRevert() {
        if (player == null || !(player.level() instanceof ServerLevel level)) {
            return;
        }
        GolemNetworks networks = GolemNetworks.get(level);
        GolemNetworks.Net net = net(level);
        if (net == null) {
            return;
        }
        for (int i = undo.size() - 1; i >= 0; i--) {
            networks.reorder(net, undo.get(i).block(), undo.get(i).before());
        }
        undo.clear();
        dirty = false;
        previewDue = -1;
        PacketDistributor.sendToPlayer(player, new GolemPayloads.TabletPreview(containerId, PREVIEW_NONE));
        send(level, true);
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

    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        if (player != null && player.level() instanceof ServerLevel level) {
            send(level, false);
            if (previewDue >= 0 && level.getGameTime() >= previewDue) {
                previewDue = -1;
                GolemNetworks.Net net = net(level);
                int moves = net == null ? PREVIEW_UNKNOWN : GolemSorter.previewMoves(level, GolemNetworks.get(level), net);
                PacketDistributor.sendToPlayer(player, new GolemPayloads.TabletPreview(containerId, moves));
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
        long signature = Objects.hash(net.id, GolemSorter.contentsVersion(level, net.id), net.priorityVersion(),
                net.version(), loaded, net.color());
        if (!force && signature == sentSignature) {
            return;
        }
        sentSignature = signature;
        sentTick = now;
        color = net.color();
        PacketDistributor.sendToPlayer(player, new GolemPayloads.TabletState(containerId, net.color(),
                GolemTabletView.build(level, GolemNetworks.get(level), net)));
    }

    @Override
    public void removed(Player who) {
        super.removed(who);
        if (dirty && player != null && player.level() instanceof ServerLevel level) {
            GolemNetworks.Net net = net(level);
            if (net != null) {
                // sorted once, now the player is done reordering
                GolemSorter.requestFullSort(level, net);
            }
            dirty = false;
        }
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
