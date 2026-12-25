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

import com.linc.alteredaether.AlteredAether;
import com.linc.alteredaether.compat.AetherSail;
import com.simibubi.create.foundation.block.connected.AllCTTypes;
import com.simibubi.create.foundation.block.connected.CTModel;
import com.simibubi.create.foundation.block.connected.CTSpriteShiftEntry;
import com.simibubi.create.foundation.block.connected.CTSpriteShifter;
import com.simibubi.create.foundation.block.connected.ConnectedTextureBehaviour;
import net.createmod.ponder.foundation.PonderIndex;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import org.jetbrains.annotations.Nullable;

/**
 * The Aether sail on the client: its film's front and back join across a sheet through Create's omnidirectional
 * connected textures, so the skyroot frame shows only round the sheet's outer edge; and its motes.
 */
public final class AetherSailClient {
    private static final CTSpriteShiftEntry FRONT = ct("front");
    private static final CTSpriteShiftEntry BACK = ct("back");
    private static final CTSpriteShiftEntry FRONT_OFF = ct("front_off");
    private static final CTSpriteShiftEntry BACK_OFF = ct("back_off");

    private static CTSpriteShiftEntry ct(String face) {
        return CTSpriteShifter.getCT(AllCTTypes.OMNIDIRECTIONAL, AlteredAether.id("block/aether_sail_" + face),
                AlteredAether.id("block/aether_sail_" + face + "_connected"));
    }

    public static void register(IEventBus modBus) {
        modBus.addListener(AetherSailClient::models);
        modBus.addListener(AetherSailClient::particles);
        modBus.addListener((FMLClientSetupEvent event) -> PonderIndex.addPlugin(new SailPonder()));
    }

    private static void particles(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(AetherSail.SAIL_MOTE.get(), SailMote.Provider::new);
    }

    private static void models(ModelEvent.ModifyBakingResult event) {
        for (BlockState state : AetherSail.SAIL.get().getStateDefinition().getPossibleStates()) {
            event.getModels().computeIfPresent(BlockModelShaper.stateToModelLocation(state),
                    (location, model) -> new CTModel(model, new Sheet()));
        }
    }

    /** Joins a sail's front and back to the sails of its sheet: the same block, facing the same way. */
    private static final class Sheet extends ConnectedTextureBehaviour.Base {
        @Override
        public @Nullable CTSpriteShiftEntry getShift(BlockState state, Direction direction,
                                                     @Nullable TextureAtlasSprite sprite) {
            if (sprite == null) {
                // CTModel asks with no sprite when it builds a face's joins (getDataType): only the CT type is used,
                // and every film entry shares it, so any one does for the front and back
                return direction.getAxis() == state.getValue(AetherSailBlock.FACING).getAxis() ? FRONT : null;
            }
            for (CTSpriteShiftEntry entry : new CTSpriteShiftEntry[]{FRONT, BACK, FRONT_OFF, BACK_OFF}) {
                if (entry.getOriginal() == sprite) {
                    return entry;
                }
            }
            return null;
        }

        /*
         * Create assumes a fixed texture orientation on each face (up = UP on walls); the sail model's film is its
         * up/down faces turned by the blockstate (AASailProvider), which on a wall leaves the front upside down to
         * that. So hand Create the film's true texture directions, pre-undoing the flips buildContext applies
         * (right reversed on positive faces, both reversed on DOWN).
         */
        @Override
        protected Direction getUpDirection(BlockAndTintGetter reader, BlockPos pos, BlockState state, Direction face) {
            Direction up = textureDirection(state, face, false);
            return face == Direction.DOWN ? up.getOpposite() : up;
        }

        @Override
        protected Direction getRightDirection(BlockAndTintGetter reader, BlockPos pos, BlockState state,
                                              Direction face) {
            Direction right = textureDirection(state, face, true);
            boolean flip = (face.getAxisDirection() == Direction.AxisDirection.POSITIVE) != (face == Direction.DOWN);
            return flip ? right.getOpposite() : right;
        }

        /**
         * The world direction of the film texture's right (u growing) or up (v shrinking) on {@code face}. Unturned,
         * the front is the model's up face (u = x, v = z: right EAST, up NORTH) and the back its down face (u = x,
         * v = 16 - z: right EAST, up SOUTH); the blockstate then turns it x, then y, as in AASailProvider.
         */
        private static Direction textureDirection(BlockState state, Direction face, boolean right) {
            Direction facing = state.getValue(AetherSailBlock.FACING);
            Direction d = right ? Direction.EAST : face == facing ? Direction.NORTH : Direction.SOUTH;
            int xTurns = switch (facing) {
                case UP -> 0;
                case DOWN -> 2;
                default -> 1;
            };
            int yTurns = switch (facing) {
                case SOUTH -> 2;
                case WEST -> 3;
                case EAST -> 1;
                default -> 0;
            };
            int x = d.getStepX();
            int y = d.getStepY();
            int z = d.getStepZ();
            for (int i = 0; i < xTurns; i++) { // x=90 takes UP to NORTH
                int turned = z;
                z = -y;
                y = turned;
            }
            for (int i = 0; i < yTurns; i++) { // y=90 takes NORTH to EAST
                int turned = -z;
                z = x;
                x = turned;
            }
            return Direction.fromDelta(x, y, z);
        }

        @Override
        public boolean connectsTo(BlockState state, BlockState other, BlockAndTintGetter reader, BlockPos pos,
                                  BlockPos otherPos, Direction face) {
            return SailSheet.joins(other, state.getValue(AetherSailBlock.FACING));
        }
    }

    private AetherSailClient() {
    }
}
