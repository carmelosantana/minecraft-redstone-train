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
package org.xpfarm.redstonetrain.display;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;
import org.xpfarm.redstonetrain.config.RtConfig;
import org.xpfarm.redstonetrain.train.Train;

/** The per-locomotive viewer index and change detection behind {@link ChargeDisplay#update}. */
class ChargeDisplayViewerTest {

    private final RtConfig config = RtConfig.from(new YamlConfiguration());

    @Test
    void ridersOfOneTrainShareOneBarAndOtherTrainsAreUntouched() {
        ChargeDisplay display = new ChargeDisplay(config);
        Train a = new Train(UUID.randomUUID());
        Train b = new Train(UUID.randomUUID());
        a.setCharge(50.0);
        b.setCharge(50.0);
        List<BossBar> aliceBars = new ArrayList<>();
        List<BossBar> bobBars = new ArrayList<>();
        List<BossBar> carolBars = new ArrayList<>();
        display.show(player(aliceBars), a);
        display.show(player(bobBars), a);
        display.show(player(carolBars), b);

        assertSame(aliceBars.getFirst(), bobBars.getFirst(), "same train, same bar");
        assertNotSame(aliceBars.getFirst(), carolBars.getFirst());
        Component carolBefore = carolBars.getFirst().name();

        a.setCharge(80.0);
        display.update(a);

        assertTrue(((net.kyori.adventure.text.TextComponent) aliceBars.getFirst().name()).content()
                .startsWith("⚡ 80%"));
        assertSame(carolBefore, carolBars.getFirst().name(), "another train's bar is not rewritten");
    }

    @Test
    void updateLeavesTheBarAloneWhenTheShownValuesAreUnchanged() {
        ChargeDisplay display = new ChargeDisplay(config);
        Train train = new Train(UUID.randomUUID());
        train.setCharge(50.0);
        List<BossBar> bars = new ArrayList<>();
        display.show(player(bars), train);
        Component before = bars.getFirst().name();

        train.setCharge(50.2); // still rounds to 50%
        display.update(train);

        assertSame(before, bars.getFirst().name());
    }

    @Test
    void hidingTheLastRiderDropsTheTrainFromTheIndex() {
        ChargeDisplay display = new ChargeDisplay(config);
        Train train = new Train(UUID.randomUUID());
        List<BossBar> bars = new ArrayList<>();
        Player rider = player(bars);
        display.show(rider, train);
        assertTrue(display.hasViewers());

        display.hide(rider);

        assertFalse(display.hasViewers());
        assertEquals(0, bars.size(), "bar hidden from the rider");
    }

    @Test
    void displayKeyChangesOnlyWithTheRoundedText() {
        assertEquals(ChargeDisplay.displayKey(50.0, 100.0, 0.32, 3),
                ChargeDisplay.displayKey(50.4, 100.0, 0.3201, 3));
        assertFalse(ChargeDisplay.displayKey(50.0, 100.0, 0.32, 3)
                == ChargeDisplay.displayKey(51.0, 100.0, 0.32, 3));
        assertFalse(ChargeDisplay.displayKey(50.0, 100.0, 0.32, 3)
                == ChargeDisplay.displayKey(50.0, 100.0, 0.37, 3));
        assertFalse(ChargeDisplay.displayKey(50.0, 100.0, 0.32, 3)
                == ChargeDisplay.displayKey(50.0, 100.0, 0.32, 4));
    }

    /** A fake rider whose currently shown bars are tracked in {@code shown}. */
    private static Player player(List<BossBar> shown) {
        UUID id = UUID.randomUUID();
        return (Player) Proxy.newProxyInstance(ChargeDisplayViewerTest.class.getClassLoader(),
                new Class<?>[] {Player.class}, (proxy, method, args) -> switch (method.getName()) {
                    case "getUniqueId" -> id;
                    case "showBossBar" -> {
                        shown.add((BossBar) args[0]);
                        yield null;
                    }
                    case "hideBossBar" -> {
                        shown.remove((BossBar) args[0]);
                        yield null;
                    }
                    case "equals" -> proxy == args[0];
                    case "hashCode" -> System.identityHashCode(proxy);
                    case "toString" -> "FakePlayer";
                    default -> throw new UnsupportedOperationException("Player#" + method.getName());
                });
    }
}
