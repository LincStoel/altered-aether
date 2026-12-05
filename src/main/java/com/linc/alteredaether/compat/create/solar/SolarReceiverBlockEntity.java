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
package com.linc.alteredaether.compat.create.solar;

import com.linc.alteredaether.compat.CreateSolar;
import com.linc.alteredaether.config.AAServerConfig;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import net.minecraft.network.chat.Component;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.protocol.Packet;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Mth;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * One block of a solar receiver. Every block knows its receiver's master, the block at the bottom north-west
 * corner, and hands its fluid face to it; the master holds the water and steam tanks for the whole receiver
 * ({@link #CAPACITY_PER_BLOCK} each per block) and does the receiver's work. A block not yet in a receiver (for the tick
 * after it is placed) holds nothing and takes no pipes.
 */
public class SolarReceiverBlockEntity extends BlockEntity implements IHaveGoggleInformation {
    /**
     * Water and steam each a block holds: a couple of seconds' worth at full heat, so a receiver whose water is cut off
     * stops steaming soon after (a large store kept a boiler running for minutes).
     */
    public static final int CAPACITY_PER_BLOCK = 100;

    @Nullable
    private BlockPos master;
    /** On the master: its receiver's width (1 to 3) and its layers. */
    private int width;
    private int layers;
    private final FluidTank water = new FluidTank(0, stack -> stack.is(Fluids.WATER)) {
        @Override
        protected void onContentsChanged() {
            setChanged();
        }
    };
    private final FluidTank steam = new FluidTank(0, stack -> stack.is(SteamFluidType.STEAM)) {
        @Override
        protected void onContentsChanged() {
            setChanged();
        }
    };
    private final IFluidHandler handler = new Handler();
    /**
     * What this block's capability hands out, one per face that can pipe: fixed for the block's life, each looking up
     * the receiver afresh on every call, so a receiver re-tiling never has to invalidate capabilities. Create's pumps
     * hold on to the capability they found, and once it is invalidated never look again: they would stop for good.
     */
    private final IFluidHandler upFace = new Face(Direction.UP);
    private final IFluidHandler downFace = new Face(Direction.DOWN);
    private final IFluidHandler anyFace = new Face(null);

    /** On the master, synced: the lenses counted, the field's height (or {@link #NO_FIELD}) and its radius. */
    private int lenses;
    private int fieldY = NO_FIELD;
    private int radius;
    /** On the master, synced: heat at full sun, the sky's share now, and so the steam now in mB per tick. */
    private float maxHeat;
    private float sun;
    public static final int NO_FIELD = Integer.MIN_VALUE;

    /** The survey under way on the master (server only): lenses still to check, and those counted so far. */
    private final LongArrayList pending = new LongArrayList();
    private final LongOpenHashSet counting = new LongOpenHashSet();
    private LongOpenHashSet counted = new LongOpenHashSet();
    private boolean surveying;
    private int clock;
    private int nextSurvey;
    private double steamOwed;
    private boolean indexed;
    /** On the master, not saved: the glow step its column was last set to; -1 to set it afresh. */
    private int shownGlow = -1;
    /** On the master, synced: whether it has run out of water. */
    private boolean dry = true;
    /** Ticks the water flowing in is averaged over. */
    private static final int FLOW_WINDOW = 20;
    /** On the master, not saved: water piped in over each of the last {@link #FLOW_WINDOW} ticks, and their sum. */
    private final int[] inflow = new int[FLOW_WINDOW];
    private int inflowSum;
    private int inflowNow;
    /**
     * On the master, synced, for the goggles: the water piped in over the last second in mB per tick, or
     * {@link #WATER_FULL} while the receiver's water is full (the pipes could give more than it boils).
     */
    private float waterFlow = WATER_FULL;
    public static final float WATER_FULL = -1;

    public SolarReceiverBlockEntity(BlockPos pos, BlockState state) {
        super(CreateSolar.SOLAR_RECEIVER_BLOCK_ENTITY.get(), pos, state);
    }

    // -- the plant --

    void serverTick() {
        if (!(level instanceof ServerLevel server) || !isMaster()) {
            return;
        }
        if (!indexed) {
            SolarIndex.of(server).addReceiver(worldPosition, width);
            indexed = true;
        }
        clock++;
        if (clock % 20 == 0) {
            float now = SolarSun.factor(server);
            if (Math.abs(now - sun) > 0.001F) {
                sun = now;
                sync();
            }
        }
        if (!surveying && clock >= nextSurvey) {
            startSurvey(server);
        }
        if (surveying) {
            int budget = AAServerConfig.get(AAServerConfig.SOLAR_RAYCASTS_PER_TICK);
            for (int i = 0; i < budget && !pending.isEmpty(); i++) {
                long lens = pending.removeLong(pending.size() - 1);
                if (sees(server, lens)) {
                    counting.add(lens);
                }
            }
            if (pending.isEmpty()) {
                finishSurvey(server);
            }
        }
        boil();
        glow(server);
    }

    /** Ticks between the end of one survey of the field and the start of the next. */
    private static final int SURVEY_REST = 100;

    /**
     * Starts a survey: the field's height is that of the lens nearest the receiver among those under open sky and below
     * its top, its radius the receiver's height above it times {@code radius_per_height} (at most {@code max_radius}),
     * and the lenses to check are those this receiver is nearest of all, at that height, inside that radius.
     */
    private void startSurvey(ServerLevel server) {
        SolarIndex index = SolarIndex.of(server);
        double[] centre = centre();
        int cap = AAServerConfig.get(AAServerConfig.SOLAR_MAX_RADIUS);
        LongArrayList mine = new LongArrayList();
        index.lensesNear(centre[0], centre[1], cap, packed -> {
            if (worldPosition.equals(index.nearestReceiver(packed, cap + 2))) {
                mine.add(packed);
            }
        });
        pending.clear();
        counting.clear();
        long nearest = 0;
        double nearestDistance = Double.MAX_VALUE;
        int top = topY();
        for (long packed : mine) {
            if (BlockPos.getY(packed) >= top || !openLens(server, packed)) {
                continue;
            }
            double distance = SolarIndex.horizontal(packed, centre[0], centre[1]);
            if (distance < nearestDistance || distance == nearestDistance && BlockPos.getY(packed) > BlockPos.getY(nearest)) {
                nearest = packed;
                nearestDistance = distance;
            }
        }
        if (nearestDistance == Double.MAX_VALUE) {
            fieldY = NO_FIELD;
            radius = 0;
        } else {
            fieldY = BlockPos.getY(nearest);
            int height = top - fieldY;
            radius = height <= 0 ? 0 : Math.min(cap,
                    (int) Math.floor(height * AAServerConfig.get(AAServerConfig.SOLAR_RADIUS_PER_HEIGHT)));
            double reach = (double) radius * radius;
            for (long packed : mine) {
                if (BlockPos.getY(packed) == fieldY && SolarIndex.horizontal(packed, centre[0], centre[1]) <= reach) {
                    pending.add(packed);
                }
            }
        }
        surveying = true;
    }

    /** Ends a survey: the lenses counted take aim at the receiver's top, those no longer counted rest. */
    private void finishSurvey(ServerLevel server) {
        surveying = false;
        nextSurvey = clock + SURVEY_REST;
        Vec3 target = target();
        for (long packed : counted) {
            if (!counting.contains(packed) && lensAt(server, packed) instanceof ZaniteLensBlockEntity lens) {
                lens.aim(null);
            }
        }
        for (long packed : counting) {
            if (lensAt(server, packed) instanceof ZaniteLensBlockEntity lens) {
                lens.aim(target);
            }
        }
        counted = new LongOpenHashSet(counting);
        int before = lenses;
        float maxBefore = maxHeat;
        lenses = counted.size();
        maxHeat = heatFor(lenses, blocks());
        if (before != lenses || maxBefore != maxHeat || clock < SURVEY_REST * 2) {
            sync();
        }
    }

    /** Lets every lens it counted rest, and leaves the index: it is no longer a receiver's master. */
    private void release() {
        if (level instanceof ServerLevel server) {
            for (long packed : counted) {
                if (lensAt(server, packed) instanceof ZaniteLensBlockEntity lens) {
                    lens.aim(null);
                }
            }
            if (indexed) {
                SolarIndex.of(server).removeReceiver(worldPosition);
            }
        }
        counted = new LongOpenHashSet();
        counting.clear();
        pending.clear();
        surveying = false;
        indexed = false;
        lenses = 0;
        fieldY = NO_FIELD;
        radius = 0;
        maxHeat = 0;
        steamOwed = 0;
    }

    @Nullable
    private static BlockEntity lensAt(ServerLevel server, long packed) {
        BlockPos pos = BlockPos.of(packed);
        return server.isLoaded(pos) ? server.getBlockEntity(pos) : null;
    }

    /** Whether the lens at {@code packed} is loaded, still there, and has open sky over it. */
    private static boolean openLens(ServerLevel server, long packed) {
        BlockPos pos = BlockPos.of(packed);
        return server.isLoaded(pos) && ZaniteLensBlock.isLens(server.getBlockState(pos))
                && ZaniteLensBlock.underOpenSky(server, pos);
    }

    /** Whether the lens at {@code packed} is still there, with open sky over it and a clear line to the receiver. */
    private boolean sees(ServerLevel server, long packed) {
        BlockPos pos = BlockPos.of(packed);
        if (!openLens(server, packed)) {
            return false;
        }
        Vec3 from = Vec3.atCenterOf(pos);
        Boolean blocked = BlockGetter.traverseBlocks(from, target(), server, (world, at) -> {
            if (at.equals(pos)) {
                return null;
            }
            if (!server.isLoaded(at)) {
                return Boolean.TRUE; // an unloaded chunk between them counts as blocked, rather than loading it
            }
            BlockState state = world.getBlockState(at);
            if (state.isAir() || ZaniteLensBlock.isLens(state) || SolarReceiverBlock.isReceiver(state)
                    || state.is(Tags.Blocks.GLASS_BLOCKS) || state.is(Tags.Blocks.GLASS_PANES)) {
                return null;
            }
            return state.getCollisionShape(world, at).isEmpty() ? null : Boolean.TRUE;
        }, world -> Boolean.FALSE);
        return !blocked;
    }

    /**
     * Heat at full sun for {@code lenses} counted lenses and a receiver of {@code blocks} blocks: a heat level per
     * {@code lenses_per_heat} lenses, up to {@code heat_per_block} a block and {@code max_heat} in all.
     */
    public static float heatFor(int lenses, int blocks) {
        float fromLenses = (float) lenses / AAServerConfig.get(AAServerConfig.SOLAR_LENSES_PER_HEAT);
        return Math.min(fromLenses, heatCap(blocks));
    }

    /** The most heat a receiver of {@code blocks} blocks can carry, at full sun with lenses to spare. */
    public static float heatCap(int blocks) {
        return Math.min((float) blocks * AAServerConfig.get(AAServerConfig.SOLAR_HEAT_PER_BLOCK),
                AAServerConfig.get(AAServerConfig.SOLAR_MAX_HEAT));
    }

    /** Glints a second on each outside face at most: a receiver carrying all the heat it can, in full sun. */
    private static final float GLINTS_PER_FACE = 1.6F;
    /** Glints a second on each outside face at the least, while any sunlight is focused on it at all. */
    private static final float GLINTS_PER_FACE_LEAST = 0.15F;
    /** No more glints a tick than this, however tall the receiver. */
    private static final int GLINTS_MOST = 6;

    /**
     * On the client, on the master: glints of focused sunlight twinkle on the receiver's outside faces while the sky
     * gives it heat, more of them the nearer it is to the most it can carry, from a sparse few to a dense shimmer.
     */
    void clientTick() {
        if (!isMaster() || level == null || width <= 0 || layers <= 0) {
            return;
        }
        float heat = heat();
        if (heat <= 0) {
            return;
        }
        float strength = Mth.clamp(heat / heatCap(blocks()), 0, 1);
        int side = width * layers;
        int cap = width * width;
        int faces = 4 * side + 2 * cap;
        float perTick = faces * Mth.lerp(strength, GLINTS_PER_FACE_LEAST, GLINTS_PER_FACE) / 20;
        RandomSource random = level.random;
        int count = Math.min(GLINTS_MOST, (int) perTick + (random.nextFloat() < perTick % 1 ? 1 : 0));
        for (int i = 0; i < count; i++) {
            glint(random, random.nextInt(faces), side, cap);
        }
    }

    /** One glint on outside face {@code face}: the four sides ({@code side} faces each), then the top and bottom. */
    private void glint(RandomSource random, int face, int side, int cap) {
        double x0 = worldPosition.getX(), y0 = worldPosition.getY(), z0 = worldPosition.getZ();
        double a = random.nextDouble() * width, up = random.nextDouble() * layers, b = random.nextDouble() * width;
        double out = 0.03, drift = 0.004 + random.nextDouble() * 0.004, rise = 0.003 + random.nextDouble() * 0.006;
        double x, y, z, dx = 0, dy = rise, dz = 0;
        if (face < 4 * side) {
            y = y0 + up;
            switch (face / side) {
                case 0 -> { x = x0 + a; z = z0 - out; dz = -drift; }
                case 1 -> { x = x0 + a; z = z0 + width + out; dz = drift; }
                case 2 -> { x = x0 - out; z = z0 + a; dx = -drift; }
                default -> { x = x0 + width + out; z = z0 + a; dx = drift; }
            }
        } else {
            boolean top = face - 4 * side < cap;
            x = x0 + a;
            z = z0 + b;
            y = top ? y0 + layers + out : y0 - out;
            dy = top ? rise + drift : -drift;
        }
        level.addParticle(CreateSolar.SOLAR_GLINT.get(), x, y, z, dx, dy, dz);
    }

    /** Sets every block of the column to the glow step for the heat focused on it now, when that step changes. */
    private void glow(ServerLevel server) {
        int step = SolarReceiverBlock.glowFor(heat());
        if (step == shownGlow) {
            return;
        }
        shownGlow = step;
        for (int y = 0; y < layers; y++) {
            for (int x = 0; x < width; x++) {
                for (int z = 0; z < width; z++) {
                    setGlow(server, worldPosition.offset(x, y, z), step);
                }
            }
        }
    }

    private static void setGlow(Level level, BlockPos pos, int step) {
        BlockState state = level.getBlockState(pos);
        if (SolarReceiverBlock.isReceiver(state) && state.getValue(SolarReceiverBlock.GLOW) != step) {
            level.setBlock(pos, state.setValue(SolarReceiverBlock.GLOW, step), Block.UPDATE_CLIENTS);
        }
    }

    /**
     * Boils water into steam at the heat the sky allows now, from the water it holds (a short store, so it runs on a
     * little while the water is cut), and measures the water piped in for the goggles.
     */
    private void boil() {
        if (dry != water.isEmpty()) {
            dry = water.isEmpty();
            sync();
        }
        int slot = clock % FLOW_WINDOW;
        inflowSum += inflowNow - inflow[slot];
        inflow[slot] = inflowNow;
        inflowNow = 0;
        float flow = water.getFluidAmount() >= water.getCapacity() ? WATER_FULL : (float) inflowSum / FLOW_WINDOW;
        // synced at most once a second, and only when it changes enough to show
        if (clock % FLOW_WINDOW == 0 && ((flow < 0) != (waterFlow < 0) || Math.abs(flow - waterFlow) > 0.25F)) {
            waterFlow = flow;
            sync();
        }
        steamOwed += steamRate();
        int amount = (int) steamOwed;
        if (amount <= 0) {
            return;
        }
        int room = steam.getCapacity() - steam.getFluidAmount();
        int made = Math.min(amount, Math.min(water.getFluidAmount(), room));
        if (made > 0) {
            water.drain(made, IFluidHandler.FluidAction.EXECUTE);
            steam.fill(new FluidStack(CreateSolar.STEAM.get(), made), IFluidHandler.FluidAction.EXECUTE);
        }
        // steam it couldn't make (no water, no room) is not owed later
        steamOwed = made < amount ? 0 : steamOwed - amount;
    }

    /** The column's centre across, as x and z. */
    private double[] centre() {
        return new double[]{worldPosition.getX() + width / 2.0, worldPosition.getZ() + width / 2.0};
    }

    /** The point the lenses aim at: the middle of the receiver's top block layer. */
    public Vec3 target() {
        double[] centre = centre();
        return new Vec3(centre[0], topY() + 0.5, centre[1]);
    }

    public int lenses() {
        return lenses;
    }

    public int fieldY() {
        return fieldY;
    }

    public int radius() {
        return radius;
    }

    public float maxHeat() {
        return maxHeat;
    }

    public float sun() {
        return sun;
    }

    /** Whether the master has no water to boil. */
    public boolean dry() {
        return dry;
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean sneaking) {
        SolarGoggles.add(this, tooltip);
        return true;
    }

    /** Heat now, with the sky's share. */
    public float heat() {
        return maxHeat * sun;
    }

    /** Steam the sky allows now in mB per tick, water permitting. */
    public float steamRate() {
        return heat() * AAServerConfig.get(AAServerConfig.SOLAR_STEAM_PER_HEAT);
    }

    /** Water piped in over the last second in mB per tick, or {@link #WATER_FULL} while its water is full. */
    public float waterFlow() {
        return waterFlow;
    }

    /** Steam made now in mB per tick: what the sky allows, while it has water. */
    public float steamMade() {
        return dry ? 0 : steamRate();
    }

    private void sync() {
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public void setRemoved() {
        if (isMaster()) {
            release();
        }
        super.setRemoved();
    }

    @Override
    public void onChunkUnloaded() {
        if (isMaster() && level instanceof ServerLevel server && indexed) {
            SolarIndex.of(server).removeReceiver(worldPosition);
            indexed = false;
        }
        super.onChunkUnloaded();
    }

    // -- the receiver it belongs to --

    @Nullable
    public BlockPos masterPos() {
        return master;
    }

    public boolean isMaster() {
        return worldPosition.equals(master);
    }

    /** Its receiver's master, if it is in a loaded receiver. */
    @Nullable
    public SolarReceiverBlockEntity master() {
        if (master == null || level == null) {
            return null;
        }
        if (isMaster()) {
            return this;
        }
        return level.isLoaded(master) && level.getBlockEntity(master) instanceof SolarReceiverBlockEntity found
                && found.isMaster() ? found : null;
    }

    public int width() {
        return width;
    }

    public int layers() {
        return layers;
    }

    /** Blocks in the master's receiver. */
    public int blocks() {
        return width * width * layers;
    }

    /** The receiver's top block's Y, from the master. */
    public int topY() {
        return worldPosition.getY() + layers - 1;
    }

    /** What pipes see on this block: water in and steam out at the master, or nothing outside a receiver. */
    @Nullable
    public IFluidHandler fluids() {
        SolarReceiverBlockEntity owner = master();
        return owner == null ? null : owner.handler;
    }

    /**
     * What a pipe on {@code side} of this block sees: the receiver's fluids on the top face of its top layer and the
     * bottom face of its bottom layer (each takes water in and gives steam out), nothing on its sides; all of it with
     * no side.
     */
    @Nullable
    public IFluidHandler port(@Nullable Direction side) {
        SolarReceiverBlockEntity owner = master();
        if (owner == null) {
            return null;
        }
        if (side == null
                || side == Direction.UP && worldPosition.getY() == owner.topY()
                || side == Direction.DOWN && worldPosition.getY() == owner.getBlockPos().getY()) {
            return owner.handler;
        }
        return null;
    }

    /**
     * The block's fluid capability on {@code side}: on its top, bottom or no side a handler that is the receiver's
     * {@link #port} for that side whenever there is one, and holds nothing and takes nothing when not; nothing on its
     * sides. It never changes, so capabilities never need invalidating.
     */
    @Nullable
    public IFluidHandler capability(@Nullable Direction side) {
        if (side == null) {
            return anyFace;
        }
        return switch (side) {
            case UP -> upFace;
            case DOWN -> downFace;
            default -> null;
        };
    }

    public FluidTank waterTank() {
        return water;
    }

    public FluidTank steamTank() {
        return steam;
    }

    /** Joins a receiver ({@code master} null: none). A master sizes its tanks; anything over the new size is lost. */
    void join(@Nullable BlockPos master, int width, int layers) {
        // a master that stays master of a column as wide keeps its lenses aimed; the next survey sets them right
        if (isMaster() && (!worldPosition.equals(master) || width != this.width)) {
            release();
        }
        this.master = master == null ? null : master.immutable();
        boolean leads = worldPosition.equals(master);
        nextSurvey = clock;
        this.width = leads ? width : 0;
        this.layers = leads ? layers : 0;
        int capacity = leads ? CAPACITY_PER_BLOCK * width * width * layers : 0;
        shownGlow = -1;
        if (level != null && !level.isClientSide) {
            reshape(master, width, layers);
        }
        resize(water, capacity);
        resize(steam, capacity);
        setChanged();
        if (level != null) {
            // no invalidateCapabilities: see upFace
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    /** Sets this block's plates and tubes for its place in the receiver (and puts out a block that's left out). */
    private void reshape(@Nullable BlockPos master, int width, int layers) {
        BlockState state = getBlockState();
        if (!SolarReceiverBlock.isReceiver(state)) {
            return;
        }
        BlockState shaped = master == null
                ? SolarReceiverBlock.shaped(state, 0, 0, 0, 1, 1).setValue(SolarReceiverBlock.GLOW, 0)
                : SolarReceiverBlock.shaped(state, worldPosition.getX() - master.getX(),
                        worldPosition.getY() - master.getY(), worldPosition.getZ() - master.getZ(), width, layers);
        if (shaped != state) {
            level.setBlock(worldPosition, shaped, Block.UPDATE_CLIENTS);
        }
    }

    private static void resize(FluidTank tank, int capacity) {
        tank.setCapacity(capacity);
        if (tank.getFluidAmount() > capacity) {
            FluidStack kept = tank.getFluid().copy();
            kept.setAmount(capacity);
            tank.setFluid(capacity == 0 ? FluidStack.EMPTY : kept);
        }
    }

    // -- saving and syncing --

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        writeShared(tag);
        if (isMaster()) {
            tag.put("Water", water.writeToNBT(registries, new CompoundTag()));
            tag.put("Steam", steam.writeToNBT(registries, new CompoundTag()));
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        master = tag.contains("Master") ? NbtUtils.readBlockPos(tag, "Master").orElse(null) : null;
        width = tag.getInt("Width");
        layers = tag.getInt("Layers");
        lenses = tag.getInt("Lenses");
        fieldY = tag.contains("FieldY") ? tag.getInt("FieldY") : NO_FIELD;
        radius = tag.getInt("Radius");
        maxHeat = tag.getFloat("MaxHeat");
        sun = tag.getFloat("Sun");
        dry = !tag.contains("Dry") || tag.getBoolean("Dry");
        waterFlow = tag.contains("WaterFlow") ? tag.getFloat("WaterFlow") : WATER_FULL;
        int capacity = isMaster() ? CAPACITY_PER_BLOCK * blocks() : 0;
        water.readFromNBT(registries, tag.getCompound("Water"));
        steam.readFromNBT(registries, tag.getCompound("Steam"));
        // a receiver saved with larger tanks keeps no more than they hold now
        resize(water, capacity);
        resize(steam, capacity);
    }

    private void writeShared(CompoundTag tag) {
        if (master != null) {
            tag.put("Master", NbtUtils.writeBlockPos(master));
        }
        tag.putInt("Width", width);
        tag.putInt("Layers", layers);
        tag.putInt("Lenses", lenses);
        tag.putInt("FieldY", fieldY);
        tag.putInt("Radius", radius);
        tag.putFloat("MaxHeat", maxHeat);
        tag.putFloat("Sun", sun);
        tag.putBoolean("Dry", dry);
        tag.putFloat("WaterFlow", waterFlow);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        writeShared(tag);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    /** Water in, steam out, at the receiver's top and bottom (see {@link #port}). */
    private final class Handler implements IFluidHandler {
        @Override
        public int getTanks() {
            return 2;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            return tank == 0 ? water.getFluid() : steam.getFluid();
        }

        @Override
        public int getTankCapacity(int tank) {
            return tank == 0 ? water.getCapacity() : steam.getCapacity();
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return tank == 0 && stack.is(Fluids.WATER);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            int filled = water.fill(resource, action);
            if (action.execute()) {
                inflowNow += filled;
            }
            return filled;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            return steam.drain(resource, action);
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            return steam.drain(maxDrain, action);
        }
    }

    /** One face's capability (see {@link #capability}): the port on that face now, or a closed one. */
    private final class Face implements IFluidHandler {
        @Nullable
        private final Direction side;

        Face(@Nullable Direction side) {
            this.side = side;
        }

        @Override
        public int getTanks() {
            IFluidHandler port = port(side);
            return port == null ? 0 : port.getTanks();
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            IFluidHandler port = port(side);
            return port == null ? FluidStack.EMPTY : port.getFluidInTank(tank);
        }

        @Override
        public int getTankCapacity(int tank) {
            IFluidHandler port = port(side);
            return port == null ? 0 : port.getTankCapacity(tank);
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            IFluidHandler port = port(side);
            return port != null && port.isFluidValid(tank, stack);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            IFluidHandler port = port(side);
            return port == null ? 0 : port.fill(resource, action);
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            IFluidHandler port = port(side);
            return port == null ? FluidStack.EMPTY : port.drain(resource, action);
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            IFluidHandler port = port(side);
            return port == null ? FluidStack.EMPTY : port.drain(maxDrain, action);
        }
    }
}
