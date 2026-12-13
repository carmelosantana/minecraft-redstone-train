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

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;
import org.xpfarm.redstonetrain.config.RtConfig;
import org.xpfarm.redstonetrain.model.ChargeModel;
import org.xpfarm.redstonetrain.model.SpeedModel;
import org.xpfarm.redstonetrain.train.Train;

/**
 * Per-rider boss bar showing a train's charge, speed, and consist size, e.g.
 * {@code ⚡ 72%  ·  6.4 b/s  ·  4 cars}.
 *
 * <p>Geyser/Bedrock safety: the Adventure boss bar API is one of the few display
 * surfaces Geyser translates faithfully to Bedrock (no GUI forms, no Java-only chat
 * input), which is why the rider HUD is a boss bar and nothing else.
 *
 * <p>The string building ({@link #format}), fill fraction ({@link #progress}), and
 * displayed speed ({@link #displaySpeed}) are pure and unit-tested headless; only
 * {@link #show}/{@link #update}/{@link #hide} touch live {@link Player}s, and their
 * rendering is validated at gate 7a. When {@code display.bossbar-enabled} is false
 * every method is a no-op.
 *
 * <p>Cost: riders of one train share one bar, indexed by locomotive, and a bar is only
 * rewritten when its rounded text would change, so the movement loop's periodic
 * {@link #update} is a map lookup for trains nobody is riding.
 */
public final class ChargeDisplay {

    private final RtConfig config;

    /**
     * One shared bar per locomotive that has riders. Adventure pushes a bar's
     * name/progress changes to every viewer, so riders of the same train share one bar
     * and {@link #update} is a single map lookup instead of a scan of every rider.
     * Main-thread only, like the registry.
     */
    private final Map<UUID, TrainBar> barsByLocomotive = new HashMap<>();

    /** Which locomotive's bar each rider is viewing. */
    private final Map<UUID, UUID> locomotiveByViewer = new HashMap<>();

    public ChargeDisplay(RtConfig config) {
        this.config = Objects.requireNonNull(config, "config");
    }

    // ------------------------------------------------------------ rider bars

    /** Shows (or refreshes) this rider's bar for the given train. */
    public void show(Player player, Train train) {
        if (!config.bossbarEnabled()) {
            return;
        }
        hide(player);
        TrainBar trainBar = barsByLocomotive.computeIfAbsent(train.locomotiveId(), id -> {
            TrainBar created = new TrainBar(BossBar.bossBar(Component.empty(), 0.0f,
                    BossBar.Color.RED, BossBar.Overlay.PROGRESS));
            created.refresh(train, config);
            return created;
        });
        trainBar.viewers.put(player.getUniqueId(), player);
        locomotiveByViewer.put(player.getUniqueId(), train.locomotiveId());
        player.showBossBar(trainBar.bar);
    }

    /**
     * Refreshes this train's shared bar, if anyone is viewing it. Cheap when nothing
     * changed: the bar is only rewritten when the displayed percent, speed, or car
     * count differs from what it already shows, so calling this from the movement loop
     * costs one map lookup for a train without riders.
     */
    public void update(Train train) {
        TrainBar trainBar = barsByLocomotive.get(train.locomotiveId());
        if (trainBar != null) {
            trainBar.refresh(train, config);
        }
    }

    /** Whether any rider currently has a bar (lets the movement loop skip HUD work). */
    public boolean hasViewers() {
        return !locomotiveByViewer.isEmpty();
    }

    /** Hides and forgets this rider's bar, if any. */
    public void hide(Player player) {
        UUID locomotiveId = locomotiveByViewer.remove(player.getUniqueId());
        if (locomotiveId == null) {
            return;
        }
        TrainBar trainBar = barsByLocomotive.get(locomotiveId);
        if (trainBar == null) {
            return;
        }
        trainBar.viewers.remove(player.getUniqueId());
        player.hideBossBar(trainBar.bar);
        if (trainBar.viewers.isEmpty()) {
            barsByLocomotive.remove(locomotiveId);
        }
    }

    /** Hides every bar (plugin shutdown). */
    public void hideAll() {
        for (TrainBar trainBar : barsByLocomotive.values()) {
            for (Player viewer : trainBar.viewers.values()) {
                viewer.hideBossBar(trainBar.bar);
            }
        }
        barsByLocomotive.clear();
        locomotiveByViewer.clear();
    }

    // ------------------------------------------------- pure, headless-testable

    /**
     * Builds the bar text, e.g. {@code ⚡ 72%  ·  6.4 b/s  ·  4 cars}: percent is
     * {@code round(charge / chargeMax * 100)} clamped to {@code [0, 100]} (0 when
     * {@code chargeMax == 0} — never NaN), speed is blocks/tick times 20 with one
     * decimal, and the car count is pluralized.
     */
    public static String format(double charge, double chargeMax, double speedBlocksPerTick,
                                int cars) {
        long percent = chargeMax > 0.0
                ? Math.round(Math.clamp(charge / chargeMax, 0.0, 1.0) * 100.0)
                : 0L;
        String blocksPerSecond = String.format(Locale.ROOT, "%.1f", speedBlocksPerTick * 20.0);
        String carsWord = cars == 1 ? "car" : "cars";
        return "⚡ " + percent + "%  ·  " + blocksPerSecond + " b/s  ·  " + cars + " " + carsWord;
    }

    /**
     * Boss-bar fill fraction: {@code charge / chargeMax} clamped to {@code [0, 1]},
     * 0 when {@code chargeMax == 0} (never NaN).
     */
    static float progress(double charge, double chargeMax) {
        if (chargeMax <= 0.0) {
            return 0.0f;
        }
        return (float) Math.clamp(charge / chargeMax, 0.0, 1.0);
    }

    /**
     * The speed shown to riders, in blocks per tick: the train's preset-adjusted
     * cruise target, or 0 when the engine is off or the battery is empty. Transient
     * powered-rail boost is deliberately excluded — the bar shows the sustained speed.
     */
    static double displaySpeed(boolean engineOn, double charge, int cars,
                               @Nullable String preset, RtConfig cfg) {
        if (!engineOn || !ChargeModel.canMove(charge)) {
            return 0.0;
        }
        return SpeedModel.withPreset(SpeedModel.cruise(cars, cfg),
                SpeedModel.presetMultiplier(preset, cfg), cfg);
    }

    /**
     * Change-detection key for a bar: the rounded values the text shows. Two states
     * with the same key render identical text, so the bar is left untouched.
     */
    static long displayKey(double charge, double chargeMax, double speedBlocksPerTick, int cars) {
        long percent = chargeMax > 0.0
                ? Math.round(Math.clamp(charge / chargeMax, 0.0, 1.0) * 100.0)
                : 0L;
        long tenthsPerSecond = Math.round(speedBlocksPerTick * 200.0);
        return (percent << 48) | (tenthsPerSecond << 16) | (cars & 0xFFFFL);
    }

    /** One train's shared bar, its riders, and the key of what it currently shows. */
    private static final class TrainBar {
        final BossBar bar;
        final Map<UUID, Player> viewers = new HashMap<>();
        long shownKey = Long.MIN_VALUE;

        TrainBar(BossBar bar) {
            this.bar = bar;
        }

        void refresh(Train train, RtConfig config) {
            double speed = displaySpeed(train.engineOn(), train.charge(), train.carCount(),
                    train.speedPreset(), config);
            long key = displayKey(train.charge(), config.chargeMax(), speed, train.carCount());
            if (key == shownKey) {
                return;
            }
            shownKey = key;
            bar.name(Component.text(
                    format(train.charge(), config.chargeMax(), speed, train.carCount())));
            bar.progress(progress(train.charge(), config.chargeMax()));
        }
    }
}
