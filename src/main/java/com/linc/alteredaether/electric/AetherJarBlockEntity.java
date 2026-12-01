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
package com.linc.alteredaether.electric;

import com.linc.alteredaether.AATags;
import com.linc.alteredaether.config.AACommonConfig;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import com.linc.alteredaether.entity.Squall;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/**
 * An Aether Jar's charge. Lightning fills it a quarter at a time ({@link #strike}), a Squall Generator behind it tops
 * it up ({@link #charge}). Cables put power in at its bottom ({@link #input}, at most {@code jar_input} FE a tick) and
 * take it out at its top ({@link #output}, at most {@code jar_output}), whichever way the jar is turned; it also pushes
 * its output into whatever at its top takes energy.
 *
 * <p>Stood on copper, it electrifies the copper instead: every block of {@code #altered_aether:charged_copper} joined to
 * the one at its bottom, up to {@code copper_max_blocks}, shocks whatever stands on it, and each one drains the jar a
 * little ({@code copper_drain} FE a tick). The live set is found again every couple of seconds, so copper laid or
 * broken joins or leaves it without the jar being told.
 *
 * <p>A lightning rod on a charged jar's top is live too: what touches it is shocked as in a storm aercloud.
 *
 * <p>The creative jar is always full, gives out whatever is asked of it, and nothing it powers drains it.
 *
 * <p>In a large jar ({@link JarMultiblock}) the controller, its bottom corner, holds the charge, the copper and the
 * cable limits, all scaled by the jars in it; every other block hands what it is asked to the controller. Each block of
 * the top layer gives out at its own top and live-wires its own rod, and each of the bottom layer takes in at its own
 * bottom and stands on copper.
 */
public class AetherJarBlockEntity extends BlockEntity {
    /** Ticks between searches of the copper under the jar. */
    private static final int COPPER_RESCAN = 40;
    /** Ticks between shocks from live copper. */
    private static final int COPPER_ZAP = 10;
    /** Ticks between looks for bodies touching a live rod; each one found is shocked one time in {@link #ROD_CHANCE}. */
    private static final int ROD_CHECK = 2;
    /** With {@link #ROD_CHECK}, the storm aercloud's one time in forty a tick. */
    private static final int ROD_CHANCE = 20;
    /** How near a body must come to a rod to touch it. */
    private static final double ROD_TOUCH = 0.05;

    /** Ticks between a block of a large jar checking its controller is still there and still has it. */
    private static final int MEMBER_CHECK = 20;

    /** The charge, held here only by a controller (a jar on its own is its own controller). */
    private int energy;
    /** Where this block's controller is; null when it is one. */
    @Nullable
    private BlockPos controller;
    /** A controller's jar: blocks on a side of its square, blocks along its length, and the way it faces. */
    private int width = 1, length = 1;
    @Nullable
    private Direction multiFacing;
    private int lastSignal = -1;
    /** FE the cables have taken out and put in this tick, as of {@link #budgetTick}. */
    private int outThisTick, inThisTick;
    private long budgetTick = Long.MIN_VALUE;
    /** Copper's drain owed below one FE, carried between ticks. */
    private double copperOwed;
    private final LongOpenHashSet copper = new LongOpenHashSet();
    private long[] copperList = new long[0];
    @Nullable
    private AABB copperBounds;
    private int lastCharge = -1;
    @Nullable
    private BlockCapabilityCache<IEnergyStorage, Direction> above;
    @Nullable
    private Direction aboveFacing;
    private final Port port = new Port();
    private final IEnergyStorage input = new OneWay(true), output = new OneWay(false);

    public AetherJarBlockEntity(BlockPos pos, BlockState state) {
        super(ElectricRegistries.AETHER_JAR_BLOCK_ENTITY.get(), pos, state);
    }

    public static int capacity() {
        return AACommonConfig.JAR_CAPACITY.get();
    }

    /** Whether this is the creative jar. */
    public boolean creative() {
        return getBlockState().getBlock() instanceof AetherJarBlock block && block.creative();
    }

    public int energy() {
        if (creative()) {
            return maxEnergy();
        }
        AetherJarBlockEntity owner = owner();
        return owner == null ? 0 : owner.energy;
    }

    /** What the whole jar this block is part of holds when full. */
    public int maxEnergy() {
        AetherJarBlockEntity owner = owner();
        return scaled(capacity(), owner == null ? 1 : owner.volume());
    }

    private static int scaled(int perJar, int jars) {
        return (int) Math.min((long) perJar * jars, Integer.MAX_VALUE);
    }

    /** The controller holding this block's charge: itself, or the one it points to; null if that isn't loaded. */
    @Nullable
    public AetherJarBlockEntity owner() {
        if (controller == null) {
            return this;
        }
        if (level != null && level.isLoaded(controller)
                && level.getBlockEntity(controller) instanceof AetherJarBlockEntity found && found.controller == null) {
            return found;
        }
        return null;
    }

    /** Where this block's controller is (its own place when it is one). */
    public BlockPos controllerPos() {
        return controller == null ? worldPosition : controller;
    }

    /** How many jar blocks are in this controller's jar. */
    public int volume() {
        return width * width * length;
    }

    public int width() {
        return width;
    }

    public int length() {
        return length;
    }

    /** The way a controller's jar faces, as it was formed. */
    public Direction multiFacing() {
        return multiFacing == null ? facing() : multiFacing;
    }

    /** The charge held in this very block, whatever it is part of. */
    int storedHere() {
        return energy;
    }

    /** Sets what this block is in its jar: called only by {@link JarMultiblock}. */
    void becomeJar(@Nullable BlockPos controller, int width, int length, Direction facing, int energy) {
        if (java.util.Objects.equals(this.controller, controller) && this.width == width && this.length == length
                && this.multiFacing == facing && this.energy == energy) {
            // already this: re-forming a jar beside it leaves it as it was, with nothing to send
            return;
        }
        this.controller = controller == null ? null : controller.immutable();
        this.width = width;
        this.length = length;
        this.multiFacing = facing;
        this.energy = energy;
        this.lastCharge = -1;
        this.lastSignal = -1;
        this.copperOwed = 0;
        clearCopper();
        setChanged();
        if (level != null && !level.isClientSide) {
            // the client draws a wide jar's top from its controller, so it needs the jar's size
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    /** Whether this block is the controller of a jar more than one block wide, which draws the jar's top. */
    public boolean drawsWideTop() {
        return controller == null && width > 1;
    }

    /** The way the jar's top points. */
    public Direction facing() {
        BlockState state = getBlockState();
        return state.hasProperty(AetherJarBlock.FACING) ? state.getValue(AetherJarBlock.FACING) : Direction.UP;
    }

    /** Both ways at once, for a side-less query (a probe, a tooltip). */
    public IEnergyStorage port() {
        return port;
    }

    /** The bottom face: takes power in. */
    public IEnergyStorage input() {
        return input;
    }

    /** The top face: gives power out. */
    public IEnergyStorage output() {
        return output;
    }

    /** Adds up to {@code amount} FE from a squall or a strike, past the cable limits; returns how much went in. */
    public int charge(int amount) {
        AetherJarBlockEntity owner = owner();
        if (creative() || owner == null) {
            return 0;
        }
        int added = Math.min(amount, owner.maxEnergy() - owner.energy);
        if (added > 0) {
            owner.energy += added;
            owner.changed();
        }
        return Math.max(added, 0);
    }

    /** Takes up to {@code amount} FE to drive something, past the cable limits; returns how much came out. */
    public int draw(int amount, boolean simulate) {
        if (creative()) {
            return Math.max(amount, 0);
        }
        AetherJarBlockEntity owner = owner();
        if (owner == null) {
            return 0;
        }
        int taken = Math.min(amount, owner.energy);
        if (taken > 0 && !simulate) {
            owner.energy -= taken;
            owner.changed();
        }
        return Math.max(taken, 0);
    }

    /** A lightning strike on the jar or on a rod on top of it. */
    public void strike() {
        charge(AACommonConfig.JAR_STRIKE_CHARGE.get());
        if (level instanceof ServerLevel server) {
            Zaps.sparks(server, Vec3.atCenterOf(worldPosition), 24);
        }
    }

    /** Whether the jar is electrifying copper right now. */
    public boolean live() {
        AetherJarBlockEntity owner = owner();
        return owner != null && !owner.copper.isEmpty() && energy() > 0;
    }

    public int liveCopper() {
        AetherJarBlockEntity owner = owner();
        return owner == null ? 0 : owner.copper.size();
    }

    /** 0 when empty, else 1 to 4 by how full one jar is: the model's glow follows it. */
    public static int chargeLevel(int energy) {
        return chargeLevel(energy, capacity());
    }

    /** 0 when empty, else 1 to 4 by how full a jar holding {@code max} is. */
    public static int chargeLevel(int energy, int max) {
        return energy <= 0 ? 0 : Mth.clamp(Mth.ceil(energy * 4.0 / max), 1, 4);
    }

    public int comparatorSignal() {
        int stored = energy();
        return stored <= 0 ? 0 : Mth.clamp(Mth.ceil(stored * 15.0 / maxEnergy()), 1, 15);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, AetherJarBlockEntity jar) {
        if (level instanceof ServerLevel server) {
            jar.tick(server, pos, state);
        }
    }

    private void tick(ServerLevel level, BlockPos pos, BlockState state) {
        long time = level.getGameTime();
        if (controller != null && (time + pos.asLong()) % MEMBER_CHECK == 0 && level.isLoaded(controller)
                && !(level.getBlockEntity(controller) instanceof AetherJarBlockEntity found && found.controller == null
                && JarMultiblock.contains(controller, found.multiFacing(), found.width, found.length, pos))) {
            // the controller is gone or no longer has this block: work the jars here out again
            JarMultiblock.reform(level, List.of(pos), null);
            return;
        }
        AetherJarBlockEntity owner = owner();
        if (owner == null) {
            return;
        }
        Direction facing = facing();
        if (owner == this) {
            controllerTick(level, pos, state, facing, time);
        }
        if (state.getValue(AetherJarBlock.TOP)) {
            if (!owner.live()) {
                push(level, pos, facing);
            }
            if (energy() > 0 && (time + pos.asLong()) % ROD_CHECK == 0) {
                liveRod(level, pos.relative(facing));
            }
        }
        if (state.getValue(AetherJarBlock.BOTTOM)) {
            feedBelow(level, pos, facing, owner);
        }
    }

    /**
     * A jar stood on another jar it can't merge with (another width, say) feeds it, top down: what it gives out, held
     * to its own out limit, goes into the jar below through the faces that touch. (The jar below doesn't push up into
     * it in turn; see {@link #stackedOn}.)
     */
    private void feedBelow(ServerLevel level, BlockPos pos, Direction facing, AetherJarBlockEntity owner) {
        if (energy() <= 0 || !(level.getBlockEntity(pos.relative(facing.getOpposite())) instanceof AetherJarBlockEntity below)
                || !stackedOn(below, facing)) {
            return;
        }
        AetherJarBlockEntity lower = below.owner();
        if (lower == null || lower == owner) {
            return;
        }
        int offer = output.extractEnergy(Integer.MAX_VALUE, true);
        if (offer > 0) {
            int accepted = below.input().receiveEnergy(offer, false);
            if (accepted > 0) {
                output.extractEnergy(accepted, false);
            }
        }
    }

    /** Whether {@code below} is a jar's top block facing {@code facing}, so a jar above it stands on it. */
    private static boolean stackedOn(AetherJarBlockEntity below, Direction facing) {
        BlockState state = below.getBlockState();
        return state.getBlock() instanceof AetherJarBlock && state.getValue(AetherJarBlock.FACING) == facing
                && state.getValue(AetherJarBlock.TOP);
    }

    /** The whole jar's copper, glow and comparator, kept by its controller. */
    private void controllerTick(ServerLevel level, BlockPos pos, BlockState state, Direction facing, long time) {
        // The copper is looked for even while the jar is empty, so a jar that runs dry and is charged again
        // (drained as fast as it fills, say) keeps its floor instead of searching it out again every tick.
        List<BlockPos> bottoms = new ArrayList<>(width * width);
        Direction[] across = JarMultiblock.across(multiFacing());
        for (int a = 0; a < width; a++) {
            for (int b = 0; b < width; b++) {
                BlockPos under = pos.relative(across[0], a).relative(across[1], b).relative(facing.getOpposite());
                if (level.getBlockState(under).is(AATags.CHARGED_COPPER)) {
                    bottoms.add(under);
                }
            }
        }
        if (!bottoms.isEmpty()) {
            electrify(level, pos, bottoms, time);
        } else if (!copper.isEmpty()) {
            clearCopper();
        }
        int charge = chargeLevel(energy(), maxEnergy());
        int signal = comparatorSignal();
        if (charge != lastCharge || signal != lastSignal) {
            boolean recharge = charge != lastCharge;
            lastCharge = charge;
            lastSignal = signal;
            JarMultiblock.forEachCell(pos, multiFacing(), width, length, at -> {
                BlockState cell = level.getBlockState(at);
                if (!(cell.getBlock() instanceof AetherJarBlock)) {
                    return;
                }
                if (recharge && cell.getValue(AetherJarBlock.CHARGE) != charge) {
                    level.setBlock(at, cell.setValue(AetherJarBlock.CHARGE, charge),
                            Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                }
                level.updateNeighbourForOutputSignal(at, cell.getBlock());
            });
        }
    }

    /** Gives this tick's output to whatever at the jar's top takes energy. */
    private void push(ServerLevel level, BlockPos pos, Direction facing) {
        if (energy() <= 0 || !creative() && level.getBlockEntity(pos.relative(facing)) instanceof AetherJarBlockEntity up
                && up.getBlockState().getValue(AetherJarBlock.FACING) == facing
                && up.getBlockState().getValue(AetherJarBlock.BOTTOM)) {
            // a jar stood on this one feeds it instead (see feedBelow); only the creative jar, which takes nothing in,
            // still fills a jar on it
            return;
        }
        if (above == null || aboveFacing != facing) {
            aboveFacing = facing;
            above = BlockCapabilityCache.create(Capabilities.EnergyStorage.BLOCK, level, pos.relative(facing),
                    facing.getOpposite());
        }
        IEnergyStorage target = above.getCapability();
        if (target != null && target.canReceive()) {
            int offer = output.extractEnergy(Integer.MAX_VALUE, true);
            if (offer > 0) {
                int accepted = target.receiveEnergy(offer, false);
                if (accepted > 0) {
                    output.extractEnergy(accepted, false);
                }
            }
        }
    }

    /** Shocks, now and then, whatever touches a lightning rod at {@code rod} standing on the jar's top. */
    private void liveRod(ServerLevel level, BlockPos rod) {
        BlockState state = level.getBlockState(rod);
        if (!AetherJarBlock.rodOn(getBlockState(), state)) {
            return;
        }
        AABB touch = state.getShape(level, rod).bounds().move(rod).inflate(ROD_TOUCH);
        float damage = AACommonConfig.STORM_AERCLOUD_DAMAGE.get().floatValue();
        Vec3 from = Vec3.atCenterOf(rod);
        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, touch, e -> !(e instanceof Squall))) {
            if (level.random.nextInt(ROD_CHANCE) == 0) {
                Zaps.zap(level, entity, from, damage);
            }
        }
    }

    private void electrify(ServerLevel level, BlockPos pos, List<BlockPos> bottoms, long time) {
        if (copper.isEmpty() || (time + pos.asLong()) % COPPER_RESCAN == 0) {
            scanCopper(level, bottoms);
        }
        if (energy() <= 0) {
            // a dry jar keeps its floor but leaves it dead until it is charged again
            copperOwed = 0;
            return;
        }
        copperOwed += AACommonConfig.COPPER_DRAIN.get() * copper.size();
        int owed = (int) copperOwed;
        if (owed > 0) {
            copperOwed -= owed;
            draw(owed, false);
        }
        if (copperBounds == null || (time + pos.asLong()) % COPPER_ZAP != 0) {
            return;
        }
        float damage = AACommonConfig.ZAP_DAMAGE.get().floatValue();
        Vec3 from = Vec3.atCenterOf(pos);
        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, copperBounds)) {
            if (entity.onGround() && copper.contains(entity.getOnPos().asLong())) {
                Zaps.zap(level, entity, from, damage);
            }
        }
        // a spark or two over the live floor, so it shows
        for (int i = 0; i < Math.min(2, copperList.length); i++) {
            BlockPos spot = BlockPos.of(copperList[level.random.nextInt(copperList.length)]);
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, spot.getX() + level.random.nextDouble(), spot.getY() + 1.05,
                    spot.getZ() + level.random.nextDouble(), 1, 0, 0, 0, 0.05);
        }
    }

    /** Finds the copper joined to {@code starts}, nearest first, up to the cap. */
    private void scanCopper(ServerLevel level, List<BlockPos> starts) {
        copper.clear();
        int cap = AACommonConfig.COPPER_MAX_BLOCKS.get();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        LongOpenHashSet seen = new LongOpenHashSet();
        for (BlockPos start : starts) {
            if (seen.add(start.asLong())) {
                queue.add(start);
            }
        }
        BlockPos start = starts.getFirst();
        int minX = start.getX(), minY = start.getY(), minZ = start.getZ();
        int maxX = minX, maxY = minY, maxZ = minZ;
        while (!queue.isEmpty() && copper.size() < cap) {
            BlockPos at = queue.poll();
            if (!level.isLoaded(at) || !level.getBlockState(at).is(AATags.CHARGED_COPPER)) {
                continue;
            }
            copper.add(at.asLong());
            minX = Math.min(minX, at.getX());
            minY = Math.min(minY, at.getY());
            minZ = Math.min(minZ, at.getZ());
            maxX = Math.max(maxX, at.getX());
            maxY = Math.max(maxY, at.getY());
            maxZ = Math.max(maxZ, at.getZ());
            for (Direction direction : Direction.values()) {
                BlockPos next = at.relative(direction);
                if (seen.add(next.asLong())) {
                    queue.add(next);
                }
            }
        }
        copperList = copper.toLongArray();
        // the blocks themselves and the space a body standing on them takes up
        copperBounds = copper.isEmpty() ? null : new AABB(minX, minY, minZ, maxX + 1, maxY + 2.5, maxZ + 1);
    }

    private void clearCopper() {
        copper.clear();
        copperList = new long[0];
        copperBounds = null;
        copperOwed = 0;
    }

    /**
     * Marks the charge changed for saving, without the comparator neighbour updates {@link #setChanged()} also does:
     * charge moves every tick a cable, floor or wheel draws on it, and the controller already tells comparators when
     * the signal changes (see controllerTick).
     */
    private void changed() {
        if (level != null) {
            level.blockEntityChanged(worldPosition);
        }
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        above = null;
    }

    /** Re-forming or turning a jar moves its power faces; cables cache them, so tell them to look again. */
    @Override
    public void setBlockState(BlockState state) {
        BlockState old = getBlockState();
        super.setBlockState(state);
        ElectricCapabilities.refreshIfChanged(level, worldPosition, old, state,
                AetherJarBlock.TOP, AetherJarBlock.BOTTOM, AetherJarBlock.FACING);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        width = Math.max(1, tag.contains("width") ? tag.getInt("width") : 1);
        length = Math.max(1, tag.contains("length") ? tag.getInt("length") : 1);
        multiFacing = tag.contains("multi_facing") ? Direction.from3DDataValue(tag.getInt("multi_facing")) : null;
        // the controller is kept as an offset, so a jar moved whole (a structure, a contraption) still finds it
        controller = tag.contains("controller") ? worldPosition.offset(BlockPos.of(tag.getLong("controller"))) : null;
        // kept whole even over the capacity, should jar_capacity have been lowered: the jar just takes no more until it
        // has given out what is over
        energy = Math.max(0, tag.getInt("energy"));
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("energy", energy);
        if (controller != null) {
            tag.putLong("controller", controller.subtract(worldPosition).asLong());
        }
        if (volume() > 1) {
            tag.putInt("width", width);
            tag.putInt("length", length);
        }
        if (multiFacing != null) {
            tag.putInt("multi_facing", multiFacing.get3DDataValue());
        }
    }

    /** A jar set down from an item: its charge goes into the jar it has just joined. */
    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        int stored = Math.max(0, input.getOrDefault(ElectricRegistries.STORED_ENERGY.get(), 0));
        AetherJarBlockEntity owner = owner();
        if (owner == null) {
            owner = this;
        }
        owner.energy = (int) Math.min((long) owner.energy + stored, Integer.MAX_VALUE);
        owner.setChanged();
    }

    /** A broken jar's item carries its even share of the large jar it was part of. */
    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder builder) {
        super.collectImplicitComponents(builder);
        AetherJarBlockEntity owner = owner();
        int share = owner == null ? 0 : owner.energy / owner.volume();
        if (share > 0 && !creative()) {
            builder.set(ElectricRegistries.STORED_ENERGY.get(), Math.min(share, capacity()));
        }
    }

    @Override
    public void removeComponentsFromTag(CompoundTag tag) {
        tag.remove("energy");
    }

    /** What the client needs: where this block sits in its jar (see {@link #drawsWideTop}). Never empty. */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("synced", true);
        if (controller != null) {
            tag.putLong("controller", controller.subtract(worldPosition).asLong());
        }
        tag.putInt("width", width);
        tag.putInt("length", length);
        if (multiFacing != null) {
            tag.putInt("multi_facing", multiFacing.get3DDataValue());
        }
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    /** Resets the per-tick cable budgets when a new tick starts. */
    private void budget() {
        long time = level == null ? 0 : level.getGameTime();
        if (time != budgetTick) {
            budgetTick = time;
            outThisTick = 0;
            inThisTick = 0;
        }
    }

    /** Takes up to {@code toReceive} through the cables, held to {@code jar_input} a tick. */
    private int receive(int toReceive, boolean simulate) {
        if (creative()) {
            return 0;
        }
        budget();
        int room = Math.min(maxEnergy() - energy, scaled(AACommonConfig.JAR_INPUT.get(), volume()) - inThisTick);
        int accepted = Math.max(0, Math.min(toReceive, room));
        if (!simulate && accepted > 0) {
            inThisTick += accepted;
            charge(accepted);
        }
        return accepted;
    }

    /** Gives up to {@code toExtract} to the cables, held to {@code jar_output} a tick (the creative jar is not held). */
    private int extract(int toExtract, boolean simulate) {
        if (creative()) {
            return Math.max(toExtract, 0);
        }
        budget();
        int available = Math.min(energy, scaled(AACommonConfig.JAR_OUTPUT.get(), volume()) - outThisTick);
        int given = Math.max(0, Math.min(toExtract, available));
        if (!simulate && given > 0) {
            outThisTick += given;
            draw(given, false);
        }
        return given;
    }

    /** The jar both ways, for a side-less query; a block of a large jar asks its controller. */
    private class Port implements IEnergyStorage {
        @Override
        public int receiveEnergy(int toReceive, boolean simulate) {
            AetherJarBlockEntity owner = owner();
            return owner == null ? 0 : owner.receive(toReceive, simulate);
        }

        @Override
        public int extractEnergy(int toExtract, boolean simulate) {
            AetherJarBlockEntity owner = owner();
            return owner == null ? 0 : owner.extract(toExtract, simulate);
        }

        @Override
        public int getEnergyStored() {
            return energy();
        }

        @Override
        public int getMaxEnergyStored() {
            return maxEnergy();
        }

        @Override
        public boolean canExtract() {
            return creative() || AACommonConfig.JAR_OUTPUT.get() > 0;
        }

        @Override
        public boolean canReceive() {
            return !creative() && AACommonConfig.JAR_INPUT.get() > 0;
        }
    }

    /** One face: the bottom only takes power in, the top only gives it out. */
    private final class OneWay extends Port {
        private final boolean in;

        OneWay(boolean in) {
            this.in = in;
        }

        @Override
        public int receiveEnergy(int toReceive, boolean simulate) {
            return in ? super.receiveEnergy(toReceive, simulate) : 0;
        }

        @Override
        public int extractEnergy(int toExtract, boolean simulate) {
            return in ? 0 : super.extractEnergy(toExtract, simulate);
        }

        @Override
        public boolean canExtract() {
            return !in && super.canExtract();
        }

        @Override
        public boolean canReceive() {
            return in && super.canReceive();
        }
    }
}
