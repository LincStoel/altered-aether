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

import java.util.List;

/** A golem screen's menu that shares the player's picks: the Golem Chest Network's and a golem tablet's. */
public interface GolemPickMenu {
    /** Server: picks storage (by inventory key), or drops it if picked. */
    void pickChests(List<Long> chests);

    /** Client: the picks as the server has them, and how many replaces of them can be undone. */
    void receivePicks(List<GolemSelections.Pick> picks, int undoable);
}
