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

import dev.engine_room.flywheel.api.instance.Instance;
import dev.engine_room.flywheel.api.visual.DynamicVisual;
import dev.engine_room.flywheel.api.visual.TickableVisual;
import dev.engine_room.flywheel.api.visualization.VisualizationContext;
import dev.engine_room.flywheel.lib.instance.InstanceTypes;
import dev.engine_room.flywheel.lib.instance.TransformedInstance;
import dev.engine_room.flywheel.lib.model.Models;
import dev.engine_room.flywheel.lib.visual.AbstractBlockEntityVisual;
import dev.engine_room.flywheel.lib.visual.SimpleDynamicVisual;
import dev.engine_room.flywheel.lib.visual.SimpleTickableVisual;
import net.createmod.catnip.animation.AnimationTickHolder;

import java.util.function.Consumer;

/**
 * A zanite lens drawn by Flywheel: the frame and lens are instances, set again only when the lens's aim moves by
 * more than about half a degree, so a field of thousands costs next to nothing while the sun stands still (as it does
 * through the Aether's eternal day). Only while a lens swings to a new aim ({@link LensMotion}) is it set each frame.
 */
public class ZaniteLensVisual extends AbstractBlockEntityVisual<ZaniteLensBlockEntity>
        implements SimpleTickableVisual, SimpleDynamicVisual {
    private final TransformedInstance frame;
    private final TransformedInstance glass;
    private LensAim shown;
    /** Whether it swung last frame, so the frame after it stops sets the final aim exactly. */
    private boolean swung;

    public ZaniteLensVisual(VisualizationContext context, ZaniteLensBlockEntity lens, float partialTick) {
        super(context, lens, partialTick);
        frame = instancerProvider().instancer(InstanceTypes.TRANSFORMED, Models.partial(SolarPartials.LENS_FRAME))
                .createInstance();
        glass = instancerProvider().instancer(InstanceTypes.TRANSFORMED, Models.partial(SolarPartials.LENS_GLASS))
                .createInstance();
        place(shown(partialTick));
        updateLight(partialTick);
    }

    @Override
    public void tick(TickableVisual.Context context) {
        LensAim aim = shown(1.0F);
        if (aim.differs(shown)) {
            place(aim);
        }
    }

    @Override
    public void beginFrame(DynamicVisual.Context context) {
        boolean swinging = blockEntity.swinging(AnimationTickHolder.getRenderTime(level));
        if (swinging || swung) {
            place(shown(context.partialTick()));
        }
        swung = swinging;
    }

    @Override
    public void update(float partialTick) {
        place(shown(partialTick));
    }

    private LensAim shown(float partialTick) {
        return blockEntity.shownAim(partialTick, AnimationTickHolder.getRenderTime(level));
    }

    private void place(LensAim aim) {
        shown = aim;
        frame.setIdentityTransform().translate(getVisualPosition()).rotateYCentered(aim.yaw()).setChanged();
        glass.setIdentityTransform().translate(getVisualPosition())
                .translate(0.5F, LensAim.PIVOT, 0.5F).rotateY(aim.yaw()).rotateX(aim.pitch())
                .translate(-0.5F, -LensAim.PIVOT, -0.5F).setChanged();
    }

    @Override
    public void updateLight(float partialTick) {
        relight(frame, glass);
    }

    @Override
    public void collectCrumblingInstances(Consumer<Instance> consumer) {
        consumer.accept(frame);
        consumer.accept(glass);
    }

    @Override
    protected void _delete() {
        frame.delete();
        glass.delete();
    }
}
