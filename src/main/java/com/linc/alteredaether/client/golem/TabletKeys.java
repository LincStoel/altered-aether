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
package com.linc.alteredaether.client.golem;

import com.linc.alteredaether.client.AerwhaleEjectKey;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.settings.IKeyConflictContext;
import net.neoforged.neoforge.client.settings.KeyModifier;
import org.lwjgl.glfw.GLFW;

/**
 * The golem tablet screen's shortcuts, rebindable in the controls screen: the selected card (the one clicked last) to
 * the top or bottom of the list, or up or down one, and undoing the last move; and the Golem Chest Network screen's
 * undo of Clear. Each is only in play while its screen is open, so they may share keys with anything else.
 */
public final class TabletKeys {
    static final IKeyConflictContext TABLET_SCREEN = new IKeyConflictContext() {
        @Override
        public boolean isActive() {
            return Minecraft.getInstance().screen instanceof GolemTabletScreen;
        }

        @Override
        public boolean conflicts(IKeyConflictContext other) {
            return this == other;
        }
    };

    static final IKeyConflictContext NETWORK_SCREEN = new IKeyConflictContext() {
        @Override
        public boolean isActive() {
            return Minecraft.getInstance().screen instanceof GolemNetworkScreen;
        }

        @Override
        public boolean conflicts(IKeyConflictContext other) {
            return this == other;
        }
    };

    public static final KeyMapping TOP =new KeyMapping("key.altered_aether.tablet_top", TABLET_SCREEN, KeyModifier.SHIFT,
            InputConstants.Type.MOUSE, GLFW.GLFW_MOUSE_BUTTON_LEFT, AerwhaleEjectKey.CATEGORY);
    public static final KeyMapping BOTTOM = new KeyMapping("key.altered_aether.tablet_bottom", TABLET_SCREEN,
            KeyModifier.ALT, InputConstants.Type.MOUSE, GLFW.GLFW_MOUSE_BUTTON_LEFT, AerwhaleEjectKey.CATEGORY);
    public static final KeyMapping UP = new KeyMapping("key.altered_aether.tablet_up", TABLET_SCREEN,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_UP, AerwhaleEjectKey.CATEGORY);
    public static final KeyMapping DOWN = new KeyMapping("key.altered_aether.tablet_down", TABLET_SCREEN,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_DOWN, AerwhaleEjectKey.CATEGORY);
    public static final KeyMapping UNDO = new KeyMapping("key.altered_aether.tablet_undo", TABLET_SCREEN,
            KeyModifier.CONTROL, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_Z, AerwhaleEjectKey.CATEGORY);
    /** The Golem Chest Network screen's: put back the picks Clear (or JEI's "+") took. */
    public static final KeyMapping NETWORK_UNDO = new KeyMapping("key.altered_aether.network_undo", NETWORK_SCREEN,
            KeyModifier.CONTROL, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_Z, AerwhaleEjectKey.CATEGORY);

    private TabletKeys() {
    }

    static void register(RegisterKeyMappingsEvent event) {
        event.register(TOP);
        event.register(BOTTOM);
        event.register(UP);
        event.register(DOWN);
        event.register(UNDO);
        event.register(NETWORK_UNDO);
    }

    /** Whether {@code key} is bound to {@code button} of the mouse, with its modifier held. */
    static boolean clicked(KeyMapping key, int button) {
        return key.isActiveAndMatches(InputConstants.Type.MOUSE.getOrCreate(button));
    }

    /** Whether {@code key} is bound to the key pressed, with its modifier held. */
    static boolean pressed(KeyMapping key, int keyCode, int scanCode) {
        return key.isActiveAndMatches(InputConstants.getKey(keyCode, scanCode));
    }
}
