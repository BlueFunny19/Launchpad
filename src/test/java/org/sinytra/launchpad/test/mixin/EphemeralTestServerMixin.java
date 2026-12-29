/*
 * Copyright (c) 2026 Sinytra
 * SPDX-License-Identifier: GPL-3.0-only WITH Classpath-exception-2.0
 */

package org.sinytra.launchpad.test.mixin;

import net.minecraft.server.MinecraftServer;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = EphemeralTestServerProvider.JUnitServer.class, remap = false)
abstract class EphemeralTestServerMixin {
    // The fixture's FML close callback calls stopServer on the JUnit worker, not the server thread.
    @Inject(method = "stopServer()V", at = @At("HEAD"), cancellable = true)
    private void haltBeforeClosingLoader(CallbackInfo ci) {
        MinecraftServer server = (MinecraftServer) (Object) this;
        if (!server.isSameThread()) {
            server.halt(true);
            ci.cancel();
        }
    }
}
