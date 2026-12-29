/*
 * Copyright (c) 2026 Sinytra
 * SPDX-License-Identifier: GPL-3.0-only WITH Classpath-exception-2.0
 */

package org.sinytra.launchpad.test;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.tooltip.TooltipLocation;
import net.neoforged.neoforge.event.RegisterTooltipAppendersEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeModificationEvent;

@Mod("launchpad_test")
public final class NativeTestMod {
    private static int attributeModificationCalls;
    private static int tooltipRegistrationCalls;

    public NativeTestMod(IEventBus bus) {
        bus.addListener(EntityAttributeModificationEvent.class, event -> {
            if (++attributeModificationCalls == 1) {
                event.add(EntityTypes.ZOMBIE, Attributes.FLYING_SPEED, 0.6);
            }
        });
        bus.addListener(RegisterTooltipAppendersEvent.class, event -> {
            if (++tooltipRegistrationCalls == 1) {
                event.registerAppender(TooltipLocation.TAIL, (stack, context, display, player, flag, tooltip) -> {
                    if (stack.is(Items.DIAMOND_SWORD)) {
                        tooltip.accept(Component.literal("Native one-shot tooltip"));
                    }
                });
            }
        });
    }

    static int attributeModificationCalls() {
        return attributeModificationCalls;
    }

    static int tooltipRegistrationCalls() {
        return tooltipRegistrationCalls;
    }
}
