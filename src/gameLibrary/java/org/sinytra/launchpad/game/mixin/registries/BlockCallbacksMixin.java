/*
 * Copyright (c) 2026 Sinytra
 * SPDX-License-Identifier: GPL-3.0-only WITH Classpath-exception-2.0
 */

package org.sinytra.launchpad.game.mixin.registries;

import net.minecraft.core.Registry;
import net.minecraft.world.level.block.Block;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "net.neoforged.neoforge.registries.NeoForgeRegistryCallbacks$BlockCallbacks")
public abstract class BlockCallbacksMixin {
    @Shadow
    public abstract void onClear(Registry<Block> registry, boolean full);

    // Reset state IDs between bakes so they match a client that has reapplied the server's registry snapshot.
    @Inject(
        method = "onBake(Lnet/minecraft/core/Registry;)V",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/state/SolidDebugger;runAndDump(Ljava/lang/Runnable;)V",
            shift = At.Shift.AFTER
        )
    )
    private void clearIdMapBeforeRebuild(Registry<Block> registry, CallbackInfo ci) {
        this.onClear(registry, false);
    }
}
