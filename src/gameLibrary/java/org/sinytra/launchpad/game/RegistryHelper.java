/*
 * Copyright (c) 2026 Sinytra
 * SPDX-License-Identifier: GPL-3.0-only WITH Classpath-exception-2.0
 */

package org.sinytra.launchpad.game;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier.Builder;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.neoforged.bus.api.Event;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.ModLoadingContext;
import net.neoforged.fml.event.IModBusEvent;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.CreativeModeTabRegistry;
import net.neoforged.neoforge.common.tooltip.ItemTooltipHandler;
import net.neoforged.neoforge.event.entity.EntityAttributeModificationEvent;
import net.neoforged.neoforge.registries.NewDatapackRegistryEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class RegistryHelper {
    public static void postSetup() {
        try {
            // Commit Fabric registrations without replaying registry events to unrelated mods.
            postDatapackRegistryEvent();
            postCommandArgumentRegisterEvent();

            postModifyEntityAttributes();
            resortCreativeTabs();
            initializeTooltips(true);
        } catch (RuntimeException | Error exception) {
            throw exception;
        } catch (Throwable exception) {
            throw new IllegalStateException("Could not finish NeoForge registry setup for Fabric mods", exception);
        }
    }

    public static void initializeTooltips(boolean afterFabricEntrypoints) {
        // With FFAPI's item module, dispatch the combined event once, after Fabric has registered its appenders.
        if (ModList.get().isLoaded("fabric_item_api_v1") == afterFabricEntrypoints) {
            ItemTooltipHandler.init();
        }
    }

    private static void postDatapackRegistryEvent() throws Throwable {
        ModContainer container = ModList.get().getModContainerById("fabric_registry_sync_v0").orElse(null);
        if (container == null) {
            return;
        }

        var lookup = privateLookup(NewDatapackRegistryEvent.class);
        var process = lookup.findVirtual(NewDatapackRegistryEvent.class, "process", MethodType.methodType(void.class));
        var event = (NewDatapackRegistryEvent) lookup
            .findConstructor(NewDatapackRegistryEvent.class, MethodType.methodType(void.class))
            .invokeExact();
        postRegistryEvent(container, event);
        process.invokeExact(event);
    }

    private static void postCommandArgumentRegisterEvent() throws Throwable {
        ModContainer container = ModList.get().getModContainerById("fabric_command_api_v2").orElse(null);
        if (container == null) {
            return;
        }

        var event = (RegisterEvent) privateLookup(RegisterEvent.class)
            .findConstructor(RegisterEvent.class, MethodType.methodType(void.class, ResourceKey.class, Registry.class))
            .invokeExact(Registries.COMMAND_ARGUMENT_TYPE, (Registry<?>) BuiltInRegistries.COMMAND_ARGUMENT_TYPE);
        postRegistryEvent(container, event);
    }

    private static <T extends Event & IModBusEvent> void postRegistryEvent(ModContainer container, T event) {
        ModLoadingContext context = ModLoadingContext.get();
        ModContainer previous = context.getActiveContainer();
        context.setActiveContainer(container);
        try {
            container.acceptEvent(event);
        } finally {
            context.setActiveContainer(previous);
        }
    }

    private static void postModifyEntityAttributes() throws Throwable {
        ModContainer container = ModList.get().getModContainerById("fabric_object_builder_api_v1").orElse(null);
        if (container == null) {
            return;
        }

        Map<EntityType<? extends LivingEntity>, Builder> modifiers = new HashMap<>();
        postRegistryEvent(container, new EntityAttributeModificationEvent(modifiers));
        if (modifiers.isEmpty()) {
            return;
        }

        @SuppressWarnings("unchecked")
        var forgeAttributes = (Map<EntityType<? extends LivingEntity>, AttributeSupplier>) privateLookup(CommonHooks.class)
            .findStaticGetter(CommonHooks.class, "FORGE_ATTRIBUTES", Map.class)
            .invokeExact();
        modifiers.forEach((type, modifier) -> {
            AttributeSupplier supplier = DefaultAttributes.getSupplier(type);
            Builder builder = supplier != null ? new Builder(supplier) : new Builder();
            builder.combine(modifier);
            forgeAttributes.put(type, builder.build());
        });
    }

    private static void resortCreativeTabs() throws Throwable {
        var defaultTabs = (List<?>) privateLookup(CreativeModeTabRegistry.class)
            .findStaticGetter(CreativeModeTabRegistry.class, "DEFAULT_TABS", List.class)
            .invokeExact();
        defaultTabs.clear();
        CreativeModeTabRegistry.sortTabs();
    }

    // NeoForge only exposes these mutations as part of its normal, earlier registry lifecycle.
    private static MethodHandles.Lookup privateLookup(Class<?> owner) throws IllegalAccessException {
        return MethodHandles.privateLookupIn(owner, MethodHandles.lookup());
    }
}
