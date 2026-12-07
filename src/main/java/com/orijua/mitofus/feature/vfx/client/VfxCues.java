/*
 * SPDX-License-Identifier: MPL-2.0
 * Copyright (c) 2026 Orijua
 *
 * This Source Code Form is subject to the terms of the
 * Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file,
 * You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.orijua.mitofus.feature.vfx.client;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.feature.vfx.VfxCue;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** The cues of the resource packs ({@code assets/<namespace>/vfx/*.json}), reloaded with the resources (F3+T). */
public final class VfxCues extends SimpleJsonResourceReloadListener {
    public static final VfxCues INSTANCE = new VfxCues();

    private Map<ResourceLocation, VfxCue> cues = Map.of();
    private final Set<ResourceLocation> reportedMissing = new HashSet<>();

    private VfxCues() {
        super(new Gson(), "vfx");
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
        Map<ResourceLocation, VfxCue> loaded = new HashMap<>();
        files.forEach((id, json) -> {
            DataResult<VfxCue> result = VfxCue.CODEC.parse(JsonOps.INSTANCE, json);
            result.error().ifPresent(error -> Mitofus.LOGGER.warn("Visual cue {} is invalid and draws nothing: {}", id, error.message()));
            result.result().ifPresent(cue -> loaded.put(id, cue));
        });
        cues = Map.copyOf(loaded);
        reportedMissing.clear();
        Mitofus.LOGGER.debug("Loaded {} visual cues", cues.size());
    }

    /** The cue, or empty with one warning per missing ID until the next reload. */
    public Optional<VfxCue> get(ResourceLocation id) {
        VfxCue cue = cues.get(id);
        if (cue == null && reportedMissing.add(id)) {
            Mitofus.LOGGER.warn("Visual cue {} does not exist; it draws nothing", id);
        }
        return Optional.ofNullable(cue);
    }
}
