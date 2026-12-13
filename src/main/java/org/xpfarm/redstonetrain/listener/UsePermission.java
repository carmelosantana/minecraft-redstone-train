/*
 * RedstoneTrain - a craftable self-propelled electric locomotive that couples
 * vanilla minecarts into charge-powered trains.
 * Copyright (C) 2026 Carmelo Santana
 *
 * This program is free software: you can redistribute it and/or modify it under the
 * terms of the GNU Affero General Public License as published by the Free Software
 * Foundation, either version 3 of the License, or (at your option) any later version.
 * See the LICENSE file at the project root for the full license text.
 */
package org.xpfarm.redstonetrain.listener;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.NamespacedKey;
import org.bukkit.permissions.Permissible;
import org.jetbrains.annotations.Nullable;
import org.xpfarm.redstonetrain.item.RtKeys;

/**
 * The single definition of {@code redstonetrain.use}, which gates crafting, placing,
 * riding, coupling, and inspecting locomotives. Every listener path that does one of
 * those checks it through here.
 */
public final class UsePermission {

    public static final String NODE = "redstonetrain.use";

    static final Component DENIED =
            Component.text("You don't have permission to use Redstone Trains.", NamedTextColor.RED);

    private UsePermission() {
    }

    public static boolean allows(Permissible who) {
        return who.hasPermission(NODE);
    }

    /** True when {@code recipeKey} is one of this plugin's crafting recipes. */
    static boolean isRtRecipe(@Nullable NamespacedKey recipeKey, RtKeys keys) {
        return recipeKey != null
                && (recipeKey.equals(keys.locomotiveRecipe) || recipeKey.equals(keys.wrenchRecipe));
    }
}
