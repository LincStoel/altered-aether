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
import com.linc.alteredaether.client.golem.GolemClientHooks;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * What the server tells clients about gravitite golems: glows, link lists for pebble holders, flying items, and the
 * Golem Chest Network screen's contents and picks; and what the screen tells the server.
 */
public final class GolemPayloads {
    private static final StreamCodec<ByteBuf, List<BlockPos>> POSITIONS = BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list());
    private static final StreamCodec<ByteBuf, List<Integer>> INTS = ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list());
    private static final StreamCodec<ByteBuf, Vec3> VEC3 = StreamCodec.composite(
            ByteBufCodecs.DOUBLE, Vec3::x, ByteBufCodecs.DOUBLE, Vec3::y, ByteBufCodecs.DOUBLE, Vec3::z, Vec3::new);

    private GolemPayloads() {
    }

    /** Kinds of glow; {@link #REFUSE} marks a golem a full network turned away, in red. */
    public static final byte LINK = 0, UNLINK = 1, SEARCH = 3, MARK = 4, REFUSE = 5;

    /**
     * Makes blocks and golems glow for the player it is sent to: {@code bright} blocks fully, {@code blocked} ones in
     * red (linked, but no golem can get at them), the {@code golems} by entity id, and a thread of particles between
     * each pair in {@code threads}. Those of the blocks in {@code strict} (storage pinned strictly) glow yellow; the
     * rest glow the colour of {@code dye}, the network's.
     */
    public record Glow(byte kind, int ticks, List<BlockPos> bright, List<BlockPos> blocked, List<Integer> golems,
                       List<Integer> threads, List<BlockPos> strict, DyeColor dye) implements CustomPacketPayload {
        public static final Type<Glow> TYPE = new Type<>(AlteredAether.id("golem_glow"));
        public static final StreamCodec<ByteBuf, Glow> STREAM_CODEC = new StreamCodec<>() {
            @Override
            public Glow decode(ByteBuf buf) {
                return new Glow(buf.readByte(), ByteBufCodecs.VAR_INT.decode(buf), POSITIONS.decode(buf),
                        POSITIONS.decode(buf), INTS.decode(buf), INTS.decode(buf), POSITIONS.decode(buf),
                        DyeColor.byId(buf.readByte()));
            }

            @Override
            public void encode(ByteBuf buf, Glow glow) {
                buf.writeByte(glow.kind());
                ByteBufCodecs.VAR_INT.encode(buf, glow.ticks());
                POSITIONS.encode(buf, glow.bright());
                POSITIONS.encode(buf, glow.blocked());
                INTS.encode(buf, glow.golems());
                INTS.encode(buf, glow.threads());
                POSITIONS.encode(buf, glow.strict());
                buf.writeByte(glow.dye().getId());
            }
        };

        public static Glow blocks(byte kind, int ticks, List<BlockPos> bright) {
            return blocks(kind, ticks, bright, List.of());
        }

        public static Glow blocks(byte kind, int ticks, List<BlockPos> bright, List<BlockPos> strict) {
            return new Glow(kind, ticks, bright, List.of(), List.of(), List.of(), strict, GravititeGolem.DEFAULT_COLOR);
        }

        public static Glow golems(byte kind, int ticks, List<Integer> golems) {
            return new Glow(kind, ticks, List.of(), List.of(), golems, List.of(), List.of(), GravititeGolem.DEFAULT_COLOR);
        }

        /** This glow in the colour of a network dyed {@code dye}. */
        public Glow in(DyeColor dye) {
            return new Glow(kind, ticks, bright, blocked, golems, threads, strict, dye);
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /**
     * A golem network as a pebble's carrier sees it: its name, mode, colour and range, its links (with those no
     * golem can get at, and those pinned strictly), where each golem sits, and the entity ids of those loaded. Sent
     * while the player carries one of its pebbles.
     */
    public record Links(UUID network, String name, byte mode, int color, int range, int linked, int maxLinks,
                        List<BlockPos> links, List<BlockPos> homes, List<Integer> members,
                        List<BlockPos> blocked, List<BlockPos> strict) implements CustomPacketPayload {
        public static final Type<Links> TYPE = new Type<>(AlteredAether.id("golem_links"));
        public static final StreamCodec<ByteBuf, Links> STREAM_CODEC = new StreamCodec<>() {
            @Override
            public Links decode(ByteBuf buf) {
                return new Links(UUIDUtil.STREAM_CODEC.decode(buf), ByteBufCodecs.STRING_UTF8.decode(buf), buf.readByte(),
                        buf.readInt(), ByteBufCodecs.VAR_INT.decode(buf), ByteBufCodecs.VAR_INT.decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf), POSITIONS.decode(buf),
                        POSITIONS.decode(buf), INTS.decode(buf), POSITIONS.decode(buf), POSITIONS.decode(buf));
            }

            @Override
            public void encode(ByteBuf buf, Links links) {
                UUIDUtil.STREAM_CODEC.encode(buf, links.network());
                ByteBufCodecs.STRING_UTF8.encode(buf, links.name());
                buf.writeByte(links.mode());
                buf.writeInt(links.color());
                ByteBufCodecs.VAR_INT.encode(buf, links.range());
                ByteBufCodecs.VAR_INT.encode(buf, links.linked());
                ByteBufCodecs.VAR_INT.encode(buf, links.maxLinks());
                POSITIONS.encode(buf, links.links());
                POSITIONS.encode(buf, links.homes());
                INTS.encode(buf, links.members());
                POSITIONS.encode(buf, links.blocked());
                POSITIONS.encode(buf, links.strict());
            }
        };

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /**
     * An item starting to fly for golem {@code golem} along {@code points} (out of a face of its chest, one axis at a
     * time, into a face of the next), taking {@code ticks}: the client times it along the same path the server did
     * (see route/FlightPath). Only a picture: the item stays in its chest until the server moves it on landing.
     */
    public record Flight(int id, int golem, ItemStack item, List<Vec3> points, int ticks) implements CustomPacketPayload {
        public static final Type<Flight> TYPE = new Type<>(AlteredAether.id("golem_flight"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Flight> STREAM_CODEC = new StreamCodec<>() {
            @Override
            public Flight decode(RegistryFriendlyByteBuf buf) {
                int id = buf.readVarInt();
                int golem = buf.readVarInt();
                ItemStack item = ItemStack.STREAM_CODEC.decode(buf);
                List<Vec3> points = VEC3.apply(ByteBufCodecs.list()).decode(buf);
                return new Flight(id, golem, item, points, buf.readVarInt());
            }

            @Override
            public void encode(RegistryFriendlyByteBuf buf, Flight flight) {
                buf.writeVarInt(flight.id());
                buf.writeVarInt(flight.golem());
                ItemStack.STREAM_CODEC.encode(buf, flight.item());
                VEC3.apply(ByteBufCodecs.list()).encode(buf, flight.points());
                buf.writeVarInt(flight.ticks());
            }
        };

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** A flight ended: it landed, or it was called off and the item fades where it is. */
    public record FlightEnd(int id, boolean landed) implements CustomPacketPayload {
        public static final Type<FlightEnd> TYPE = new Type<>(AlteredAether.id("golem_flight_end"));
        public static final StreamCodec<ByteBuf, FlightEnd> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, FlightEnd::id, ByteBufCodecs.BOOL, FlightEnd::landed, FlightEnd::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /**
     * What a network's storage holds, for the Golem Chest Network screen open as container {@code containerId}: sent
     * when it opens and again whenever the storage changes while it is open.
     */
    public record NetworkContents(int containerId, GolemNetworkView.Contents contents) implements CustomPacketPayload {
        public static final Type<NetworkContents> TYPE = new Type<>(AlteredAether.id("golem_network_contents"));
        public static final StreamCodec<RegistryFriendlyByteBuf, NetworkContents> STREAM_CODEC = new StreamCodec<>() {
            @Override
            public NetworkContents decode(RegistryFriendlyByteBuf buf) {
                return new NetworkContents(buf.readVarInt(), GolemNetworkView.Contents.decode(buf));
            }

            @Override
            public void encode(RegistryFriendlyByteBuf buf, NetworkContents payload) {
                buf.writeVarInt(payload.containerId());
                payload.contents().encode(buf);
            }
        };

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    private static final StreamCodec<ByteBuf, DyeColor> DYE = ByteBufCodecs.BYTE.map(b -> DyeColor.byId(b), d -> (byte) d.getId());

    /**
     * Where a player's picks in network {@code net} are held, each in its colour, glowing for {@code ticks} more,
     * fading: replaces whatever was sent before for that network.
     */
    public record SelectionGlow(UUID net, List<Lit> lit) implements CustomPacketPayload {
        public record Lit(DyeColor color, int ticks, List<BlockPos> positions) {
            static final StreamCodec<ByteBuf, Lit> STREAM_CODEC = StreamCodec.composite(DYE, Lit::color,
                    ByteBufCodecs.VAR_INT, Lit::ticks, POSITIONS, Lit::positions, Lit::new);
        }

        public static final Type<SelectionGlow> TYPE = new Type<>(AlteredAether.id("golem_selection_glow"));
        public static final StreamCodec<ByteBuf, SelectionGlow> STREAM_CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC, SelectionGlow::net, Lit.STREAM_CODEC.apply(ByteBufCodecs.list()), SelectionGlow::lit,
                SelectionGlow::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    private static final StreamCodec<ByteBuf, List<Long>> LONGS = ByteBufCodecs.VAR_LONG.apply(ByteBufCodecs.list());
    /**
     * Storage keys a client sends: no more than a network can link (max_links, at most 256, times 16 golems), so a
     * client can't send a list of any length. Keys outside the network are dropped where they are used.
     */
    private static final StreamCodec<ByteBuf, List<Long>> CLIENT_KEYS =
            ByteBufCodecs.VAR_LONG.apply(ByteBufCodecs.list(256 * 16));

    /**
     * The player's picks in the network the screen open as {@code containerId} shows, in order, with their colours;
     * for storage picked from a golem tablet, its inventory keys (empty for an item); and how many replaces of them
     * (Clear, JEI's "+") can be undone.
     */
    public record Picks(int containerId, List<ItemStack> items, List<DyeColor> colors, List<List<Long>> chests,
                        List<Boolean> selected, int undoable) implements CustomPacketPayload {
        public static final Type<Picks> TYPE = new Type<>(AlteredAether.id("golem_picks"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Picks> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Picks::containerId, ItemStack.STREAM_CODEC.apply(ByteBufCodecs.list()), Picks::items,
                DYE.apply(ByteBufCodecs.list()), Picks::colors, LONGS.apply(ByteBufCodecs.list()), Picks::chests,
                ByteBufCodecs.BOOL.apply(ByteBufCodecs.list()), Picks::selected, ByteBufCodecs.VAR_INT, Picks::undoable,
                Picks::new);

        static Picks of(int containerId, List<GolemSelections.Pick> picks) {
            return of(containerId, picks, 0);
        }

        public static Picks of(int containerId, List<GolemSelections.Pick> picks, int undoable) {
            List<ItemStack> items = new ArrayList<>();
            List<DyeColor> colors = new ArrayList<>();
            List<List<Long>> chests = new ArrayList<>();
            List<Boolean> selected = new ArrayList<>();
            for (GolemSelections.Pick pick : picks) {
                items.add(pick.item());
                colors.add(pick.color());
                chests.add(pick.chests());
                selected.add(pick.selected());
            }
            return new Picks(containerId, items, colors, chests, selected, undoable);
        }

        /** The picks again, glow times left out. */
        public List<GolemSelections.Pick> picks() {
            List<GolemSelections.Pick> out = new ArrayList<>();
            for (int i = 0; i < items.size() && i < colors.size(); i++) {
                out.add(new GolemSelections.Pick(items.get(i), colors.get(i), 0,
                        i < chests.size() ? List.copyOf(chests.get(i)) : List.of(),
                        i < selected.size() && selected.get(i)));
            }
            return List.copyOf(out);
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /**
     * From the screen open as {@code containerId}: pick {@code items} (one: toggle it) or, with {@code replace}, make
     * them the picks (none: clear them).
     */
    public record Pick(int containerId, boolean replace, List<ItemStack> items) implements CustomPacketPayload {
        public static final Type<Pick> TYPE = new Type<>(AlteredAether.id("golem_pick"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Pick> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Pick::containerId, ByteBufCodecs.BOOL, Pick::replace,
                ItemStack.STREAM_CODEC.apply(ByteBufCodecs.list(GolemSelections.MAX)), Pick::items, Pick::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** From the Golem Chest Network screen open as {@code containerId}: put back the picks the last replace took. */
    public record PickUndo(int containerId) implements CustomPacketPayload {
        public static final Type<PickUndo> TYPE = new Type<>(AlteredAether.id("golem_pick_undo"));
        public static final StreamCodec<ByteBuf, PickUndo> STREAM_CODEC = ByteBufCodecs.VAR_INT.map(PickUndo::new,
                PickUndo::containerId);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** From a screen open as {@code containerId}: pick storage (a golem tablet's card, or a chain), or drop it. */
    public record ChestPick(int containerId, List<Long> chests) implements CustomPacketPayload {
        public static final Type<ChestPick> TYPE = new Type<>(AlteredAether.id("golem_chest_pick"));
        public static final StreamCodec<ByteBuf, ChestPick> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, ChestPick::containerId, CLIENT_KEYS, ChestPick::chests, ChestPick::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** A golem tablet's list, for its screen open as {@code containerId}, with the network's colour now. */
    public record TabletState(int containerId, DyeColor color, GolemTabletView.View view) implements CustomPacketPayload {
        public static final Type<TabletState> TYPE = new Type<>(AlteredAether.id("golem_tablet_state"));
        public static final StreamCodec<RegistryFriendlyByteBuf, TabletState> STREAM_CODEC = new StreamCodec<>() {
            @Override
            public TabletState decode(RegistryFriendlyByteBuf buf) {
                return new TabletState(buf.readVarInt(), DyeColor.byId(buf.readByte()), GolemTabletView.View.decode(buf));
            }

            @Override
            public void encode(RegistryFriendlyByteBuf buf, TabletState payload) {
                buf.writeVarInt(payload.containerId());
                buf.writeByte(payload.color().getId());
                payload.view().encode(buf);
            }
        };

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** From a golem tablet's screen: move {@code block} to just before {@code before} ({@link #BOTTOM}: the bottom). */
    public record TabletReorder(int containerId, List<Long> block, long before) implements CustomPacketPayload {
        public static final long BOTTOM = Long.MIN_VALUE;
        public static final Type<TabletReorder> TYPE = new Type<>(AlteredAether.id("golem_tablet_reorder"));
        public static final StreamCodec<ByteBuf, TabletReorder> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, TabletReorder::containerId, CLIENT_KEYS, TabletReorder::block,
                ByteBufCodecs.VAR_LONG, TabletReorder::before, TabletReorder::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** From a golem tablet's screen: undo this player's moves. */
    public record TabletRevert(int containerId) implements CustomPacketPayload {
        public static final Type<TabletRevert> TYPE = new Type<>(AlteredAether.id("golem_tablet_revert"));
        public static final StreamCodec<ByteBuf, TabletRevert> STREAM_CODEC = ByteBufCodecs.VAR_INT.map(TabletRevert::new,
                TabletRevert::containerId);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** From a golem tablet's screen: select storage (a card, or its chain), or with none, drop the selection. */
    public record TabletSelect(int containerId, List<Long> chests) implements CustomPacketPayload {
        public static final Type<TabletSelect> TYPE = new Type<>(AlteredAether.id("golem_tablet_select"));
        public static final StreamCodec<ByteBuf, TabletSelect> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, TabletSelect::containerId, CLIENT_KEYS, TabletSelect::chests, TabletSelect::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** From a golem tablet's screen: undo this player's last move. */
    public record TabletUndo(int containerId) implements CustomPacketPayload {
        public static final Type<TabletUndo> TYPE = new Type<>(AlteredAether.id("golem_tablet_undo"));
        public static final StreamCodec<ByteBuf, TabletUndo> STREAM_CODEC = ByteBufCodecs.VAR_INT.map(TabletUndo::new,
                TabletUndo::containerId);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    @EventBusSubscriber(modid = AlteredAether.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
    public static final class Registration {
        @SubscribeEvent
        public static void register(RegisterPayloadHandlersEvent event) {
            PayloadRegistrar registrar = event.registrar("8");
            // the handlers run only on clients; the client classes load only when one does
            registrar.playToClient(Glow.TYPE, Glow.STREAM_CODEC, (payload, context) -> GolemClientHooks.glow(payload));
            registrar.playToClient(Links.TYPE, Links.STREAM_CODEC, (payload, context) -> GolemClientHooks.links(payload));
            registrar.playToClient(Flight.TYPE, Flight.STREAM_CODEC, (payload, context) -> GolemClientHooks.flight(payload));
            registrar.playToClient(FlightEnd.TYPE, FlightEnd.STREAM_CODEC,
                    (payload, context) -> GolemClientHooks.flightEnd(payload));
            registrar.playToClient(NetworkContents.TYPE, NetworkContents.STREAM_CODEC,
                    (payload, context) -> GolemClientHooks.networkContents(payload));
            registrar.playToClient(SelectionGlow.TYPE, SelectionGlow.STREAM_CODEC,
                    (payload, context) -> GolemClientHooks.selectionGlow(payload));
            registrar.playToClient(Picks.TYPE, Picks.STREAM_CODEC, (payload, context) -> GolemClientHooks.picks(payload));
            registrar.playToClient(TabletState.TYPE, TabletState.STREAM_CODEC,
                    (payload, context) -> GolemClientHooks.tabletState(payload));
            registrar.playToServer(ChestPick.TYPE, ChestPick.STREAM_CODEC, (payload, context) -> {
                if (context.player() instanceof ServerPlayer player && player.containerMenu instanceof GolemPickMenu menu
                        && player.containerMenu.containerId == payload.containerId() && !payload.chests().isEmpty()) {
                    menu.pickChests(payload.chests());
                }
            });
            registrar.playToServer(TabletReorder.TYPE, TabletReorder.STREAM_CODEC, (payload, context) -> {
                if (context.player() instanceof ServerPlayer player && player.containerMenu instanceof GolemTabletMenu menu
                        && menu.containerId == payload.containerId()) {
                    menu.serverReorder(payload.block(), payload.before() == TabletReorder.BOTTOM ? null : payload.before());
                }
            });
            registrar.playToServer(TabletRevert.TYPE, TabletRevert.STREAM_CODEC, (payload, context) -> {
                if (context.player() instanceof ServerPlayer player && player.containerMenu instanceof GolemTabletMenu menu
                        && menu.containerId == payload.containerId()) {
                    menu.serverRevert();
                }
            });
            registrar.playToServer(TabletSelect.TYPE, TabletSelect.STREAM_CODEC, (payload, context) -> {
                if (context.player() instanceof ServerPlayer player && player.containerMenu instanceof GolemTabletMenu menu
                        && menu.containerId == payload.containerId()) {
                    menu.serverSelect(payload.chests());
                }
            });
            registrar.playToServer(TabletUndo.TYPE, TabletUndo.STREAM_CODEC, (payload, context) -> {
                if (context.player() instanceof ServerPlayer player && player.containerMenu instanceof GolemTabletMenu menu
                        && menu.containerId == payload.containerId()) {
                    menu.serverUndo();
                }
            });
            registrar.playToServer(Pick.TYPE, Pick.STREAM_CODEC, (payload, context) -> {
                if (context.player() instanceof ServerPlayer player && player.containerMenu instanceof GolemNetworkMenu menu
                        && menu.containerId == payload.containerId()) {
                    menu.pick(payload.replace(), payload.items());
                }
            });
            registrar.playToServer(PickUndo.TYPE, PickUndo.STREAM_CODEC, (payload, context) -> {
                if (context.player() instanceof ServerPlayer player && player.containerMenu instanceof GolemNetworkMenu menu
                        && menu.containerId == payload.containerId()) {
                    menu.serverUndoPicks();
                }
            });
        }

        private Registration() {
        }
    }
}
