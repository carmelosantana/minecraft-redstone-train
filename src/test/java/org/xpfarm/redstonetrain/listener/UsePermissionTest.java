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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Proxy;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Minecart;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.vehicle.VehicleEnterEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.Test;
import org.xpfarm.redstonetrain.config.RtConfig;
import org.xpfarm.redstonetrain.display.ChargeDisplay;
import org.xpfarm.redstonetrain.item.HeadlessKeys;
import org.xpfarm.redstonetrain.item.RtItems;
import org.xpfarm.redstonetrain.item.RtKeys;
import org.xpfarm.redstonetrain.train.Train;
import org.xpfarm.redstonetrain.train.TrainCodec;
import org.xpfarm.redstonetrain.train.TrainRegistry;

/**
 * {@code redstonetrain.use} on the train paths that can be driven headless: right-
 * clicking a member and mounting one. The fake player throws on anything but the
 * permission check and messages, so a handler that reached the inventory or the
 * boss bar before checking would fail here.
 */
class UsePermissionTest {

    private final RtKeys keys = HeadlessKeys.create();
    private final RtConfig config = RtConfig.from(new YamlConfiguration());
    private final TrainRegistry registry = new TrainRegistry();
    private final AtomicInteger messages = new AtomicInteger();
    private final AtomicInteger engineStarts = new AtomicInteger();

    private InteractionListener listener() {
        return new InteractionListener(fake(Plugin.class), config, registry, new TrainCodec(keys),
                new RtItems(keys), new ChargeDisplay(config), engineStarts::incrementAndGet);
    }

    @Test
    void clickingALocomotiveWithoutPermissionIsCancelledAndChangesNothing() {
        UUID locoId = UUID.randomUUID();
        Train train = new Train(locoId);
        registry.register(train);

        PlayerInteractEntityEvent event = new PlayerInteractEntityEvent(
                player(Set.of()), minecart(locoId), EquipmentSlot.HAND);
        listener().onPlayerInteractEntity(event);

        assertTrue(event.isCancelled());
        assertFalse(train.engineOn(), "engine must not toggle");
        assertEquals(1, messages.get());
        assertEquals(0, engineStarts.get());
    }

    @Test
    void mountingATrainCarWithoutPermissionIsCancelled() {
        UUID locoId = UUID.randomUUID();
        UUID carId = UUID.randomUUID();
        Train train = new Train(locoId);
        registry.register(train);
        registry.coupleCar(train, carId);

        VehicleEnterEvent event = new VehicleEnterEvent(minecart(carId), player(Set.of()));
        listener().onVehicleEnter(event);

        assertTrue(event.isCancelled());
    }

    @Test
    void mountingAPlainMinecartIsNotAffected() {
        VehicleEnterEvent event = new VehicleEnterEvent(minecart(UUID.randomUUID()), player(Set.of()));
        listener().onVehicleEnter(event);

        assertFalse(event.isCancelled());
    }

    @Test
    void recipeKeyMatchesOnlyThePluginsRecipes() {
        assertTrue(UsePermission.isRtRecipe(keys.locomotiveRecipe, keys));
        assertTrue(UsePermission.isRtRecipe(keys.wrenchRecipe, keys));
        assertFalse(UsePermission.isRtRecipe(NamespacedKey.minecraft("minecart"), keys));
        assertFalse(UsePermission.isRtRecipe(null, keys));
    }

    @Test
    void allowsChecksTheDeclaredNode() {
        assertTrue(UsePermission.allows(player(Set.of("redstonetrain.use"))));
        assertFalse(UsePermission.allows(player(Set.of())));
    }

    private Player player(Set<String> permissions) {
        UUID id = UUID.randomUUID();
        return (Player) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] {Player.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "hasPermission" -> permissions.contains(String.valueOf(args[0]));
                    case "getUniqueId" -> id;
                    case "sendMessage" -> {
                        messages.incrementAndGet();
                        yield null;
                    }
                    case "equals" -> proxy == args[0];
                    case "hashCode" -> System.identityHashCode(proxy);
                    case "toString" -> "FakePlayer";
                    default -> throw new UnsupportedOperationException("Player#" + method.getName());
                });
    }

    private static Minecart minecart(UUID id) {
        return (Minecart) Proxy.newProxyInstance(UsePermissionTest.class.getClassLoader(),
                new Class<?>[] {Minecart.class}, (proxy, method, args) -> switch (method.getName()) {
                    case "getUniqueId" -> id;
                    case "equals" -> proxy == args[0];
                    case "hashCode" -> System.identityHashCode(proxy);
                    case "toString" -> "FakeMinecart";
                    default -> throw new UnsupportedOperationException("Minecart#" + method.getName());
                });
    }

    @SuppressWarnings("unchecked")
    private static <T> T fake(Class<T> type) {
        return (T) Proxy.newProxyInstance(UsePermissionTest.class.getClassLoader(), new Class<?>[] {type},
                (proxy, method, args) -> switch (method.getName()) {
                    case "equals" -> proxy == args[0];
                    case "hashCode" -> System.identityHashCode(proxy);
                    case "toString" -> "Fake" + type.getSimpleName();
                    default -> throw new UnsupportedOperationException(type.getSimpleName() + "#" + method.getName());
                });
    }
}
