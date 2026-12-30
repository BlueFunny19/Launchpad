/*
 * Copyright (c) 2026 Sinytra
 * SPDX-License-Identifier: GPL-3.0-only WITH Classpath-exception-2.0
 */

package org.sinytra.launchpad.testmod.mixin;

import org.sinytra.launchpad.testmod.CommonMain;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(CommonMain.class)
public class NestedSelectorMixin {
    @Inject(method = "nestedSelectorResult()I -> getAsInt()I", at = @At("HEAD"), cancellable = true)
    private static void overrideSupplier(CallbackInfoReturnable<Integer> cir) {
        cir.setReturnValue(41);
    }
}
