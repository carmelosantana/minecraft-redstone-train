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

import java.util.Objects;
import org.bukkit.Keyed;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.Recipe;
import org.xpfarm.redstonetrain.item.RtItems;
import org.xpfarm.redstonetrain.item.RtKeys;

/**
 * Enforces {@link UsePermission#NODE} on the paths that do not involve an existing
 * train: crafting the Locomotive or Train Wrench, and placing a Locomotive. Runs early
 * ({@code LOW}) so the denial is visible to {@link CouplingListener}'s {@code MONITOR}
 * placement tracking, which then never tags the cart. Riding and right-clicking an
 * existing train are gated in {@link InteractionListener}; auto-coupling a placed
 * minecart is gated in {@link CouplingListener}.
 *
 * <p>Geyser/Bedrock safety: crafting-result and interaction cancellation only.
 */
public final class UsePermissionListener implements Listener {

    private final RtItems items;
    private final RtKeys keys;

    public UsePermissionListener(RtItems items, RtKeys keys) {
        this.items = Objects.requireNonNull(items, "items");
        this.keys = Objects.requireNonNull(keys, "keys");
    }

    /** Hides the crafting result from a player who may not craft train items. */
    @EventHandler(priority = EventPriority.LOW)
    public void onPrepareCraft(PrepareItemCraftEvent event) {
        if (!isRtRecipe(event.getRecipe())) {
            return;
        }
        for (HumanEntity viewer : event.getViewers()) {
            if (!UsePermission.allows(viewer)) {
                event.getInventory().setResult(null);
                return;
            }
        }
    }

    /** Belt and braces for clients that take the result anyway (shift-click, lag). */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onCraft(CraftItemEvent event) {
        if (isRtRecipe(event.getRecipe()) && !UsePermission.allows(event.getWhoClicked())) {
            event.setCancelled(true);
        }
    }

    /** A player without permission cannot place a Locomotive on a rail. */
    @EventHandler(priority = EventPriority.LOW)
    public void onPlaceLocomotive(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK
                || !items.isLocomotive(event.getItem())) {
            return;
        }
        Player player = event.getPlayer();
        if (!UsePermission.allows(player)) {
            event.setUseItemInHand(Event.Result.DENY);
            player.sendMessage(UsePermission.DENIED);
        }
    }

    private boolean isRtRecipe(Recipe recipe) {
        return recipe instanceof Keyed keyed && UsePermission.isRtRecipe(keyed.getKey(), keys);
    }
}
