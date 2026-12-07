/*
 * SPDX-License-Identifier: MPL-2.0
 * Copyright (c) 2026 Orijua
 *
 * This Source Code Form is subject to the terms of the
 * Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file,
 * You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.orijua.mitofus.feature.vfx;

import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Optional;

/** The palette a cue draws with: steel for effects with no element, otherwise the element's approved palette. */
public final class VfxPalette {
    public static final byte STEEL = 0;
    /** Index = palette byte; index 0 (steel) has no element. Matches the element_type data files. */
    private static final List<String> ELEMENTS = List.of("", "fire", "water", "lightning", "earth", "light", "shadow");

    private VfxPalette() {
    }

    public static byte of(Optional<ResourceLocation> element) {
        if (element.isEmpty()) {
            return STEEL;
        }
        int index = ELEMENTS.indexOf(element.get().getPath());
        return index > 0 ? (byte) index : STEEL;
    }
}
