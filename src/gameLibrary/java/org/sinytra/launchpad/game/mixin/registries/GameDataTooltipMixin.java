/*
 * Copyright (c) 2026 Sinytra
 * SPDX-License-Identifier: GPL-3.0-only WITH Classpath-exception-2.0
 */

package org.sinytra.launchpad.game.mixin.registries;

import net.neoforged.neoforge.registries.GameData;
import org.sinytra.launchpad.game.RegistryHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = GameData.class, remap = false)
public class GameDataTooltipMixin {
    @Redirect(method = "postRegisterEvents()V", at = @At(value = "INVOKE", target = "Lnet/neoforged/neoforge/common/tooltip/ItemTooltipHandler;init()V"))
    private static void initializeTooltipsBeforeFabricEntrypoints() {
        RegistryHelper.initializeTooltips(false);
    }
}
