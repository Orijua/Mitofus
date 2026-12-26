/*
 * SPDX-License-Identifier: MPL-2.0
 * Copyright (c) 2026 Orijua
 *
 * This Source Code Form is subject to the terms of the
 * Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file,
 * You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package com.orijua.mitofus.feature.weapon.client;

import com.orijua.mitofus.feature.weapon.ArrowLooks;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.TippableArrowRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.projectile.Arrow;

/**
 * The vanilla arrow renderer, with the look of the named weapon that shot the arrow when it has one
 * ({@link ArrowLooks}): {@code <namespace>:textures/entity/projectiles/<path>.png}, in the vanilla arrow layout. Arrows
 * without a look, tipped arrows included, draw exactly as vanilla.
 */
public class SignatureArrowRenderer extends TippableArrowRenderer {
    public SignatureArrowRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(Arrow arrow) {
        return ArrowLooks.of(arrow).map(SignatureArrowRenderer::texture).orElseGet(() -> super.getTextureLocation(arrow));
    }

    static ResourceLocation texture(ResourceLocation look) {
        return look.withPath(path -> "textures/entity/projectiles/" + path + ".png");
    }
}
