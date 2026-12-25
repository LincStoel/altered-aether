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
package com.linc.alteredaether.compat.create;

import com.linc.alteredaether.AlteredAether;
import com.linc.alteredaether.electric.AetherJarBlock;
import com.linc.alteredaether.electric.AetherJarBlockEntity;
import com.linc.alteredaether.electric.ArcPayload;
import com.linc.alteredaether.electric.ElectricRegistries;
import com.linc.alteredaether.electric.JarPonderText;
import com.linc.alteredaether.electric.SquallGeneratorBlock;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.ParticleEmitter;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.element.ElementLink;
import net.createmod.ponder.api.element.EntityElement;
import net.createmod.ponder.api.registration.PonderPlugin;
import net.createmod.ponder.api.registration.PonderSceneRegistrationHelper;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.api.scene.Selection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.LightningRodBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The Aether Jar's Ponder scenes: charging it with lightning, the live copper it stands on (a zombie walks onto it),
 * the live rod on its top, large jars, and charging it from a Squall Generator (also opened on the generator). The
 * schematics are tools/ponder/make_jar_scenes.py's; the words are {@link JarPonderText}'s.
 *
 * <p>Ponder runs no server, so nothing here happens by itself: the scenes set the jars' glow, their place in a large
 * jar and the shocks by hand, as the server would. Ponder never moves a mob either, so the zombies are slid along by
 * {@link LivingEntity#lerpTo}, as a client moves the mobs a server tells it about, and walk as they go.
 */
public final class JarPonder implements PonderPlugin {
    private static final ResourceLocation JAR = AlteredAether.id("aether_jar");
    private static final ResourceLocation GENERATOR = AlteredAether.id("squall_generator");
    /** A zombie's yaw facing north (-z) and west (-x). */
    private static final float NORTH = 180, WEST = 90;
    /** Ticks a lightning rod stays powered after a shock lands on it, in the generator scene. */
    private static final int ROD_PULSE = 8;

    @Override
    public String getModId() {
        return AlteredAether.MOD_ID;
    }

    @Override
    public void registerScenes(PonderSceneRegistrationHelper<ResourceLocation> helper) {
        helper.forComponents(JAR)
                .addStoryBoard(JarPonderText.LIGHTNING.id(), JarPonder::lightning)
                .addStoryBoard(JarPonderText.COPPER.id(), JarPonder::copper)
                .addStoryBoard(JarPonderText.LIVE_ROD.id(), JarPonder::liveRod)
                .addStoryBoard(JarPonderText.LARGE.id(), JarPonder::large)
                .addStoryBoard(JarPonderText.GENERATOR.id(), JarPonder::generator);
        helper.forComponents(GENERATOR)
                .addStoryBoard(JarPonderText.GENERATOR.id(), JarPonder::generator);
    }

    /** Layout: a jar at (2,1,2) with a lightning rod on its top. */
    private static void lightning(SceneBuilder scene, SceneBuildingUtil util) {
        JarPonderText.Scene text = JarPonderText.LIGHTNING;
        scene.title(text.id(), text.header());
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(10);

        BlockPos jar = util.grid().at(2, 1, 2);
        BlockPos rod = jar.above();
        scene.world().showSection(util.select().position(jar), Direction.DOWN);
        scene.idle(10);
        scene.idle(line(scene, text, 0, util.vector().centerOf(jar)) + 10);

        scene.world().showSection(util.select().position(rod), Direction.DOWN);
        scene.idle(10);
        int shown = line(scene, text, 1, util.vector().topOf(rod));
        scene.idle(30);
        bolt(scene, util.vector().topOf(rod));
        scene.idle(2);
        charge(scene, util.select().position(jar), 1);
        scene.idle(shown + 10 - 32);

        shown = line(scene, text, 2, util.vector().centerOf(jar));
        for (int level = 2; level <= 4; level++) {
            scene.idle(25);
            bolt(scene, util.vector().topOf(rod));
            scene.idle(2);
            charge(scene, util.select().position(jar), level);
        }
        scene.idle(shown + 10 - 3 * 27);

        scene.idle(line(scene, text, 3, util.vector().blockSurface(jar, Direction.WEST)) + 10);

        scene.world().hideSection(util.select().position(rod), Direction.UP);
        scene.idle(10);
        scene.world().destroyBlock(jar);
        scene.world().createItemEntity(util.vector().centerOf(jar),
                new Vec3(0, 0.2, 0), new ItemStack(ElectricRegistries.AETHER_JAR_ITEM.get()));
        scene.idle(line(scene, text, 4, util.vector().centerOf(jar)) + 10);
        scene.markAsFinished();
    }

    /** Layout: a jar at (1,1,2) on a patch of copper set into the floor at (1..4, 0, 1..3). */
    private static void copper(SceneBuilder scene, SceneBuildingUtil util) {
        JarPonderText.Scene text = JarPonderText.COPPER;
        scene.title(text.id(), text.header());
        scene.configureBasePlate(0, 0, 7);
        scene.showBasePlate();
        scene.idle(10);

        BlockPos jar = util.grid().at(1, 1, 2);
        scene.world().showSection(util.select().position(jar), Direction.DOWN);
        scene.idle(10);
        charge(scene, util.select().position(jar), 4);
        int shown = line(scene, text, 0, util.vector().centerOf(jar));
        scene.idle(20);
        liveCopper(scene, 1, 1, 4, 3, 420);
        scene.idle(shown + 10 - 20);

        scene.overlay().chaseBoundingBoxOutline(PonderPalette.GREEN, "copper", new AABB(1, 0, 1, 5, 1, 4), reading(text, 1));
        scene.idle(line(scene, text, 1, util.vector().topOf(util.grid().at(3, 0, 2))) + 10);

        // a zombie walks up from the south onto the copper, and is thrown back off it
        Vec3 start = new Vec3(3.5, 1, 5.8), onto = new Vec3(3.5, 1, 2.5), back = new Vec3(3.5, 1, 4.6);
        ElementLink<EntityElement> zombie = zombie(scene, start, NORTH, false);
        scene.idle(10);
        walk(scene, zombie, onto, 50);
        scene.idle(6);
        shock(scene, zombie, onto, back);
        scene.idle(line(scene, text, 2, onto.add(0, 1.4, 0)) + 10);

        scene.idle(line(scene, text, 3, util.vector().centerOf(jar)) + 10);

        // one in leather boots walks across from the east, unharmed
        Vec3 east = new Vec3(6.4, 1, 1.5), across = new Vec3(2.6, 1, 1.5);
        ElementLink<EntityElement> booted = zombie(scene, east, WEST, true);
        scene.idle(10);
        liveCopper(scene, 1, 1, 4, 3, 120);
        walk(scene, booted, across, 50);
        scene.idle(line(scene, text, 4, across.add(0, 0.2, 0)) + 10);
        scene.markAsFinished();
    }

    /** Layout: a jar sunk into the floor's front edge at (2,0,0), so its side shows, a lightning rod standing up out of it. */
    private static void liveRod(SceneBuilder scene, SceneBuildingUtil util) {
        JarPonderText.Scene text = JarPonderText.LIVE_ROD;
        scene.title(text.id(), text.header());
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(10);

        BlockPos jar = util.grid().at(2, 0, 0);
        BlockPos rod = jar.above();
        scene.world().showSection(util.select().position(rod), Direction.DOWN);
        scene.idle(10);
        charge(scene, util.select().position(jar), 4);
        scene.idle(line(scene, text, 0, util.vector().centerOf(rod)) + 10);

        // a zombie walks into the rod and is shocked; it comes back and leans on it until the next one
        Vec3 start = new Vec3(2.5, 1, 4.6), touch = new Vec3(2.5, 1, 0.95), back = new Vec3(2.5, 1, 2.0);
        ElementLink<EntityElement> zombie = zombie(scene, start, NORTH, false);
        scene.idle(10);
        walk(scene, zombie, touch, 30);
        scene.idle(6);
        shock(scene, zombie, touch, back);
        line(scene, text, 1, util.vector().topOf(rod));
        scene.idle(20);
        walk(scene, zombie, touch, 20);
        scene.idle(35);
        shock(scene, zombie, touch, back);
        scene.idle(40);

        scene.idle(line(scene, text, 2, util.vector().centerOf(jar)) + 10);
        scene.markAsFinished();
    }

    /** Layout: a formed 2x2x2 jar at (2..3, 1..2, 2..3), lightning rods on its back two top blocks (z 3). */
    private static void large(SceneBuilder scene, SceneBuildingUtil util) {
        JarPonderText.Scene text = JarPonderText.LARGE;
        scene.title(text.id(), text.header());
        scene.configureBasePlate(0, 0, 7);
        scene.showBasePlate();
        scene.idle(10);

        BlockPos corner = util.grid().at(2, 1, 2);
        Selection bottom = util.select().fromTo(2, 1, 2, 3, 1, 3);
        Selection top = util.select().fromTo(2, 2, 2, 3, 2, 3);
        Selection whole = util.select().fromTo(2, 1, 2, 3, 2, 3);
        Selection rods = util.select().fromTo(2, 3, 3, 3, 3, 3);

        // four jars set down one by one, on their own until they join
        for (int y = 1; y <= 2; y++) {
            for (int x = 2; x <= 3; x++) {
                for (int z = 2; z <= 3; z++) {
                    single(scene, util, util.grid().at(x, y, z));
                }
            }
        }
        for (int[] at : new int[][]{{2, 2}, {3, 2}, {2, 3}, {3, 3}}) {
            scene.world().showSection(util.select().position(at[0], 1, at[1]), Direction.DOWN);
            scene.idle(6);
        }
        scene.idle(10);
        form(scene, util, corner, 2, 1, false);
        scene.idle(line(scene, text, 0, util.vector().topOf(util.grid().at(3, 1, 3))) + 10);

        scene.world().showSection(top, Direction.DOWN);
        scene.idle(10);
        form(scene, util, corner, 2, 2, false);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.WHITE, "jar", new AABB(2, 1, 2, 4, 3, 4), reading(text, 1));
        scene.idle(line(scene, text, 1, util.vector().topOf(util.grid().at(3, 2, 3))) + 10);

        // rods on the top layer; lightning on one fills the whole jar by its share
        scene.world().showSection(rods, Direction.DOWN);
        scene.idle(5);
        form(scene, util, corner, 2, 2, true);
        scene.idle(10);
        int shown = line(scene, text, 2, util.vector().topOf(util.grid().at(3, 3, 3)));
        scene.idle(30);
        bolt(scene, util.vector().topOf(util.grid().at(2, 3, 3)));
        scene.idle(2);
        charge(scene, whole, 1);
        scene.idle(shown + 10 - 32);

        scene.overlay().chaseBoundingBoxOutline(PonderPalette.GREEN, "bottom", new AABB(2, 1, 2, 4, 1.1, 4), reading(text, 3));
        scene.idle(line(scene, text, 3, util.vector().blockSurface(util.grid().at(3, 1, 2), Direction.DOWN)) + 10);

        // a front block of the bottom layer broken out: the rest re-form as three columns and a jar on its own
        BlockPos broken = util.grid().at(3, 1, 2);
        scene.world().destroyBlock(broken);
        scene.world().createItemEntity(util.vector().centerOf(broken), new Vec3(0.05, 0.25, 0.1),
                new ItemStack(ElectricRegistries.AETHER_JAR_ITEM.get()));
        scene.idle(4);
        for (int[] column : new int[][]{{2, 2}, {2, 3}, {3, 3}}) {
            form(scene, util, util.grid().at(column[0], 1, column[1]), 1, 2, column[1] == 3);
        }
        single(scene, util, util.grid().at(3, 2, 2));
        charge(scene, whole, 1);
        scene.idle(line(scene, text, 4, util.vector().centerOf(broken)) + 10);
        scene.markAsFinished();
    }

    /**
     * Layout: a Squall Generator at (3,2,5) on a holystone brick block, facing north (to the viewer) down a gap to a
     * lightning rod at (3,2,1) on a jar at (3,1,1).
     */
    private static void generator(SceneBuilder scene, SceneBuildingUtil util) {
        JarPonderText.Scene text = JarPonderText.GENERATOR;
        scene.title(text.id(), text.header());
        scene.configureBasePlate(0, 0, 7);
        scene.showBasePlate();
        scene.idle(10);

        BlockPos generator = util.grid().at(3, 2, 5);
        BlockPos jar = util.grid().at(3, 1, 1);
        BlockPos rod = jar.above();
        scene.world().showSection(util.select().fromTo(3, 1, 5, 3, 2, 5), Direction.DOWN);
        scene.idle(10);
        scene.idle(line(scene, text, 0, util.vector().blockSurface(generator, Direction.NORTH)) + 10);

        ItemStack aercloud = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("aether:blue_aercloud")));
        scene.overlay().showControls(util.vector().topOf(generator), Pointing.DOWN, 30).rightClick()
                .withItem(aercloud);
        scene.idle(10);
        scene.world().modifyBlock(generator, state -> state.setValue(SquallGeneratorBlock.LIT, true), false);
        int shown = line(scene, text, 1, util.vector().topOf(generator));
        Vec3 from = util.vector().centerOf(generator);
        // its shocks go two blocks out with nothing to make for
        for (int i = 0; i < 3; i++) {
            scene.idle(20);
            arc(scene, from, util.vector().centerOf(generator.north(2)));
        }
        scene.idle(shown + 10 - 3 * 20);

        scene.world().showSection(util.select().position(jar), Direction.DOWN);
        scene.idle(5);
        scene.world().showSection(util.select().position(rod), Direction.DOWN);
        scene.idle(10);
        shown = line(scene, text, 2, util.vector().topOf(rod));
        for (int i = 0; i < shown / 20; i++) {
            scene.idle(20 - ROD_PULSE);
            rodShock(scene, from, rod);
        }
        scene.idle(20);

        line(scene, text, 3, util.vector().centerOf(jar));
        for (int i = 0; i < 8; i++) {
            scene.idle(20 - ROD_PULSE);
            rodShock(scene, from, rod);
            if (i % 2 == 1) {
                charge(scene, util.select().position(jar), i / 2 + 1);
            }
        }
        scene.idle(20);
        shown = line(scene, text, 4, util.vector().topOf(generator));
        for (int i = 0; i <= shown / 20; i++) {
            scene.idle(20 - ROD_PULSE);
            rodShock(scene, from, rod);
        }
        scene.idle(10);
        scene.markAsFinished();
    }

    // ---- the jars

    /** Sets the glow of every jar block in {@code jars}. */
    private static void charge(SceneBuilder scene, Selection jars, int level) {
        scene.world().modifyBlocks(jars, state -> state.hasProperty(AetherJarBlock.CHARGE)
                ? state.setValue(AetherJarBlock.CHARGE, level) : state, false);
    }

    /** Makes the block at {@code at} a jar on its own with no rod on it, as the server's re-forming would. */
    private static void single(SceneBuilder scene, SceneBuildingUtil util, BlockPos at) {
        scene.world().modifyBlock(at, state -> jarState(state, true, true, true, true, true, true, false), false);
        scene.world().modifyBlockEntityNBT(util.select().position(at), AetherJarBlockEntity.class, tag -> {
            tag.remove("controller");
            tag.remove("width");
            tag.remove("length");
            tag.remove("multi_facing");
        });
    }

    /**
     * Makes the upright {@code width} x {@code width} x {@code length} jar with its controller at {@code corner}, as
     * {@code JarMultiblock.form} would: each block's place in it, and the controller's size; {@code rods} says whether
     * the back row (highest z) of its top layer has lightning rods on it.
     */
    private static void form(SceneBuilder scene, SceneBuildingUtil util, BlockPos corner, int width, int length,
                             boolean rods) {
        for (int y = 0; y < length; y++) {
            for (int x = 0; x < width; x++) {
                for (int z = 0; z < width; z++) {
                    BlockPos at = corner.offset(x, y, z);
                    boolean topLayer = y == length - 1, bottomLayer = y == 0;
                    boolean north = z == 0, south = z == width - 1, west = x == 0, east = x == width - 1;
                    boolean rod = rods && z == width - 1;
                    scene.world().modifyBlock(at, state -> jarState(state, topLayer, bottomLayer, north, east, south,
                            west, rod), false);
                    BlockPos offset = corner.subtract(at);
                    boolean controller = offset.equals(BlockPos.ZERO);
                    scene.world().modifyBlockEntityNBT(util.select().position(at), AetherJarBlockEntity.class, tag -> {
                        if (controller) {
                            tag.remove("controller");
                            tag.putInt("width", width);
                            tag.putInt("length", length);
                        } else {
                            tag.putLong("controller", offset.asLong());
                            tag.remove("width");
                            tag.remove("length");
                        }
                        tag.putInt("multi_facing", Direction.UP.get3DDataValue());
                    });
                }
            }
        }
    }

    private static BlockState jarState(BlockState state, boolean top, boolean bottom, boolean north, boolean east,
                                       boolean south, boolean west, boolean rod) {
        if (!(state.getBlock() instanceof AetherJarBlock)) {
            return state;
        }
        boolean[] walls = {north, east, south, west};
        BlockState placed = state.setValue(AetherJarBlock.TOP, top).setValue(AetherJarBlock.BOTTOM, bottom)
                .setValue(AetherJarBlock.ROD, rod);
        for (int i = 0; i < 4; i++) {
            placed = placed.setValue(AetherJarBlock.WALLS[i], walls[i]);
        }
        return placed;
    }

    // ---- lightning and shocks

    /** A bolt of lightning striking down at {@code at}, only to be seen, and a flash of sparks there. */
    private static void bolt(SceneBuilder scene, Vec3 at) {
        scene.world().createEntity(level -> {
            LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
            bolt.moveTo(at);
            bolt.setVisualOnly(true);
            return bolt;
        });
        scene.effects().emitParticles(at, sparks(0.4), 10, 3);
    }

    /** A Squall Generator's arc, drawn as the client draws one the server sends. */
    private static void arc(SceneBuilder scene, Vec3 from, Vec3 to) {
        scene.addInstruction(ponder -> ArcPayload.draw(ponder.getWorld(), from, to));
    }

    /**
     * A shock from the generator to the rod: the arc, and the rod's flash of redstone power as it lands, as
     * {@code onLightningStrike} gives one. Takes {@link #ROD_PULSE} ticks.
     */
    private static void rodShock(SceneBuilder scene, Vec3 from, BlockPos rod) {
        arc(scene, from, Vec3.atCenterOf(rod));
        scene.world().modifyBlock(rod, state -> state.setValue(LightningRodBlock.POWERED, true), false);
        scene.idle(ROD_PULSE);
        scene.world().modifyBlock(rod, state -> state.setValue(LightningRodBlock.POWERED, false), false);
    }

    /** Sparks over the live copper from (x0, z0) to (x1, z1) for {@code ticks}, now and then, as the server sends. */
    private static void liveCopper(SceneBuilder scene, int x0, int z0, int x1, int z1, int ticks) {
        ParticleEmitter emitter = (level, x, y, z) -> {
            RandomSource random = level.random;
            level.addParticle(ParticleTypes.ELECTRIC_SPARK, x0 + random.nextDouble() * (x1 - x0 + 1), 1.05,
                    z0 + random.nextDouble() * (z1 - z0 + 1), 0, 0.05, 0);
        };
        scene.effects().emitParticles(Vec3.ZERO, emitter, 0.2F, ticks);
    }

    /** Sparks bursting out every way from a point, {@code spread} blocks about it, as {@code Zaps.sparks} sends. */
    private static ParticleEmitter sparks(double spread) {
        return (level, x, y, z) -> {
            RandomSource random = level.random;
            level.addParticle(ParticleTypes.ELECTRIC_SPARK, x + (random.nextDouble() - 0.5) * spread,
                    y + (random.nextDouble() - 0.5) * spread, z + (random.nextDouble() - 0.5) * spread,
                    (random.nextDouble() - 0.5) * 0.3, (random.nextDouble() - 0.5) * 0.3,
                    (random.nextDouble() - 0.5) * 0.3);
        };
    }

    // ---- zombies

    /** A silent zombie standing at {@code at} facing {@code yaw}, in leather boots if {@code boots}. */
    private static ElementLink<EntityElement> zombie(SceneBuilder scene, Vec3 at, float yaw, boolean boots) {
        return scene.world().createEntity(level -> {
            Zombie zombie = EntityType.ZOMBIE.create(level);
            zombie.setSilent(true);
            zombie.moveTo(at.x, at.y, at.z, yaw, 0);
            zombie.xo = zombie.xOld = at.x;
            zombie.yo = zombie.yOld = at.y;
            zombie.zo = zombie.zOld = at.z;
            zombie.setYHeadRot(yaw);
            zombie.yHeadRotO = yaw;
            zombie.setYBodyRot(yaw);
            zombie.yBodyRotO = yaw;
            if (boots) {
                zombie.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.LEATHER_BOOTS));
            }
            return zombie;
        });
    }

    /**
     * Slides the zombie to {@code to} over {@code ticks}, keeping its last position a tick behind it so its legs swing
     * with the step it takes (Ponder keeps its own last position for drawing, but not the one walking reads).
     */
    private static void walk(SceneBuilder scene, ElementLink<EntityElement> zombie, Vec3 to, int ticks) {
        scene.world().modifyEntity(zombie, entity -> entity.lerpTo(to.x, to.y, to.z, entity.getYRot(),
                entity.getXRot(), ticks));
        for (int i = 0; i < ticks + 2; i++) {
            scene.world().modifyEntity(zombie, entity -> {
                entity.xo = entity.getX();
                entity.yo = entity.getY();
                entity.zo = entity.getZ();
            });
            scene.idle(1);
        }
    }

    /** A shock: the zombie flinches red in a burst of sparks and is thrown from {@code at} back to {@code back}. */
    private static void shock(SceneBuilder scene, ElementLink<EntityElement> zombie, Vec3 at, Vec3 back) {
        scene.effects().emitParticles(at.add(0, 1, 0), sparks(0.5), 8, 1);
        scene.world().modifyEntity(zombie, entity -> {
            if (entity instanceof LivingEntity living) {
                living.animateHurt(0);
            }
        });
        Vec3 hop = at.add(back).scale(0.5).add(0, 0.35, 0);
        walk(scene, zombie, hop, 3);
        walk(scene, zombie, back, 3);
    }

    /** Shows the {@code index}th line, pointing at {@code at}, for as long as it takes to read; returns those ticks. */
    private static int line(SceneBuilder scene, JarPonderText.Scene text, int index, Vec3 at) {
        int ticks = reading(text, index);
        scene.overlay().showText(ticks).text(text.line(index)).pointAt(at).placeNearTarget().attachKeyFrame();
        return ticks;
    }

    private static int reading(JarPonderText.Scene text, int index) {
        return ReadingTime.of(text.line(index));
    }
}
