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
package com.linc.alteredaether.compat.sail;

import com.linc.alteredaether.compat.AetherSail;
import com.linc.alteredaether.config.AAServerConfig;
import dev.ryanhcode.sable.api.block.BlockEntitySubLevelActor;
import dev.ryanhcode.sable.api.physics.force.ForceGroups;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3d;
import org.joml.Vector3dc;

/**
 * An Aether sail's working parts. On the server it keeps its sheet counted ({@link SailSheet}): every
 * {@link #RECOUNT} ticks or so, and soon after anything about it changes, one sail counts the whole sheet and tells
 * every sail in it, so a sheet is counted about once per period however big it is. Its {@link AetherSailBlock#LIT}
 * follows. The sheet's first sail plays its shimmer now and then.
 *
 * <p>On a Sable ship, each lit sail pushes the ship in its physics tick: along the level part of its front's facing
 * in the world (so a tilted sail tacks, pushing cos(tilt) as hard), {@code thrust_per_sail} times the ship's currents
 * ({@link SailShips}), less as the ship nears its top speed ({@link SailMath#falloff}) or the edge of the loaded world
 * ({@link SailMath#speedCap}), and pushing back past either.
 *
 * <p>On the client a lit sail lets the odd mote of white or violet light drift off its mirrored back.
 */
public class AetherSailBlockEntity extends BlockEntity implements BlockEntitySubLevelActor {
    /** About how often a sheet is counted, in ticks. */
    static final int RECOUNT = 40;
    /** A count younger than this, made by another sail of the sheet, stands. */
    private static final int FRESH = 30;
    /** One sail in this many sends off a mote each tick, while lit. */
    private static final int MOTE_ODDS = 90;
    private static final int SHIMMER_MIN = 100, SHIMMER_SPREAD = 160;

    /** Whether outside the Aether counts as the Aether: for the dev GameTests, whose server has no Aether. */
    public static boolean anyDimension = false;

    private int scanIn = 1;
    private long counted = Long.MIN_VALUE;
    private boolean leader;
    /** The game tick this sail's push was last counted toward its ship's sum. */
    private long pushCounted = Long.MIN_VALUE;
    private int shimmerIn = SHIMMER_MIN;

    public AetherSailBlockEntity(BlockPos pos, BlockState state) {
        super(AetherSail.SAIL_BLOCK_ENTITY.get(), pos, state);
    }

    /** Has the sheet counted again on the next tick. */
    void requestScan() {
        scanIn = 1;
    }

    /** Whether the sails at work in {@code level} catch anything: only the Aether's currents carry them. */
    public static boolean worksIn(Level level) {
        return anyDimension || level.dimension().equals(AetherSail.AETHER);
    }

    void serverTick() {
        Level level = getLevel();
        if (level == null) {
            return;
        }
        long time = level.getGameTime();
        boolean due = scanIn > 0 && --scanIn == 0;
        if (!due && (time + getBlockPos().hashCode()) % RECOUNT == 0 && time - counted >= FRESH) {
            due = true;
        }
        if (due) {
            count(level, time);
        }
        if (leader && getBlockState().getValue(AetherSailBlock.LIT) && --shimmerIn <= 0) {
            RandomSource random = level.getRandom();
            shimmerIn = SHIMMER_MIN + random.nextInt(SHIMMER_SPREAD);
            level.playSound(null, getBlockPos(), AetherSail.SHIMMER.get(), SoundSource.BLOCKS, 0.35F,
                    0.9F + random.nextFloat() * 0.35F);
        }
    }

    /** Counts this sail's sheet and tells every sail in it whether it's lit and which of them is the leader. */
    private void count(Level level, long time) {
        Direction facing = getBlockState().getValue(AetherSailBlock.FACING);
        SailSheet sheet = SailSheet.scan(level, getBlockPos(), facing);
        boolean lit = sheet.big() && !sheet.powered() && worksIn(level);
        BlockPos leaderPos = sheet.leader();
        for (BlockPos pos : sheet.sails()) {
            if (!(level.getBlockEntity(pos) instanceof AetherSailBlockEntity sail)) {
                continue;
            }
            sail.counted = time;
            sail.leader = pos.equals(leaderPos);
            BlockState state = sail.getBlockState();
            if (state.getValue(AetherSailBlock.LIT) != lit) {
                level.setBlock(pos, state.setValue(AetherSailBlock.LIT, lit), Block.UPDATE_CLIENTS);
            }
        }
    }

    void clientTick() {
        Level level = getLevel();
        if (level == null || !getBlockState().getValue(AetherSailBlock.LIT)) {
            return;
        }
        RandomSource random = level.getRandom();
        if (random.nextInt(MOTE_ODDS) != 0) {
            return;
        }
        Direction facing = getBlockState().getValue(AetherSailBlock.FACING);
        Direction back = facing.getOpposite();
        // anywhere on the back face, just off it, drifting slowly away
        double u = random.nextDouble() - 0.5, v = random.nextDouble() - 0.5;
        Direction[] plane = SailSheet.inPlane(facing);
        // the plane's sides come in opposite pairs, so the first and third lie across each other
        Direction a = plane[0], b = plane[2];
        double x = getBlockPos().getX() + 0.5 + back.getStepX() * 0.15 + a.getStepX() * u + b.getStepX() * v;
        double y = getBlockPos().getY() + 0.5 + back.getStepY() * 0.15 + a.getStepY() * u + b.getStepY() * v;
        double z = getBlockPos().getZ() + 0.5 + back.getStepZ() * 0.15 + a.getStepZ() * u + b.getStepZ() * v;
        double speed = 0.006 + random.nextDouble() * 0.008;
        level.addParticle(AetherSail.SAIL_MOTE.get(), x, y, z, back.getStepX() * speed,
                back.getStepY() * speed + 0.002, back.getStepZ() * speed);
    }

    // -- on a Sable ship --

    @Override
    public void sable$tick(ServerSubLevel subLevel) {
        BlockState state = getBlockState();
        long time = subLevel.getLevel().getGameTime();
        // Sable may tick a sail more than once a game tick: its push counts once
        if (state.getValue(AetherSailBlock.LIT) && time != pushCounted) {
            pushCounted = time;
            SailShips.Ship ship = SailShips.update(subLevel);
            ship.pushes(fullPush(state, subLevel.logicalPose(), ship, new Vector3d()));
        }
    }

    /**
     * The sail's full push, before any falloff, and its level direction in the world into {@code direction}: along the
     * level part of its front's facing, cos(tilt) as hard as a level sail's. Zero for a sail facing straight up or down.
     */
    private static double fullPush(BlockState state, Pose3dc pose, SailShips.Ship ship, Vector3d direction) {
        Direction facing = state.getValue(AetherSailBlock.FACING);
        pose.transformNormal(direction.set(facing.getStepX(), facing.getStepY(), facing.getStepZ()));
        direction.y = 0;
        double level = direction.length();
        if (level < 1.0E-3) {
            return 0;
        }
        direction.div(level);
        return AAServerConfig.get(AAServerConfig.SAIL_THRUST) * ship.strength * level;
    }

    @Override
    public void sable$physicsTick(ServerSubLevel subLevel, RigidBodyHandle handle, double timeStep) {
        BlockState state = getBlockState();
        if (!state.getValue(AetherSailBlock.LIT)) {
            return;
        }
        SailShips.Ship ship = SailShips.get(subLevel);
        if (ship == null) {
            return;
        }
        Pose3dc pose = subLevel.logicalPose();
        Vector3d push = new Vector3d();
        double full = fullPush(state, pose, ship, push);
        if (full <= 0) {
            return;
        }
        Vector3dc velocity = subLevel.latestLinearVelocity;
        double along = velocity.x() * push.x + velocity.z() * push.z;
        double share = Math.min(SailMath.falloff(along, ship.top), ship.capFor(push.x, push.z));
        push.mul(full * share * timeStep);
        pose.transformNormalInverse(push);
        // pushed at the ship's centre-of-mass height: sails set off to one side still turn the ship, but sails standing
        // high over a small hull can't roll it over
        Vector3dc centre = subLevel.getMassTracker().getCenterOfMass();
        Vector3d at = new Vector3d(getBlockPos().getX() + 0.5, centre.y(), getBlockPos().getZ() + 0.5);
        subLevel.getOrCreateQueuedForceGroup(ForceGroups.PROPULSION.get()).applyAndRecordPointForce(at, push);
    }
}
