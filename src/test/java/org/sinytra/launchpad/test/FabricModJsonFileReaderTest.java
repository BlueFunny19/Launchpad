/*
 * Copyright (c) 2026 Sinytra
 * SPDX-License-Identifier: GPL-3.0-only WITH Classpath-exception-2.0
 */

package org.sinytra.launchpad.test;

import net.fabricmc.loader.impl.metadata.LoaderModMetadata;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.jarcontents.JarContents;
import net.neoforged.fml.loading.moddiscovery.ModFile;
import net.neoforged.fml.loading.moddiscovery.ModFileParser.MixinConfig;
import net.neoforged.neoforgespi.locating.ForgeFeature;
import net.neoforged.neoforgespi.locating.IModFile;
import net.neoforged.neoforgespi.locating.ModFileDiscoveryAttributes;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.sinytra.launchpad.api.FabricModFactory;
import org.sinytra.launchpad.impl.LaunchpadImpl;
import org.sinytra.launchpad.service.FabricModJsonFileReader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.jar.Attributes;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.jar.JarOutputStream;
import java.util.jar.Manifest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FabricModJsonFileReaderTest {
    private static final String MAIN_ENTRYPOINT = "org.sinytra.launchpad.testmod.CommonMain";
    private static final ModFileDiscoveryAttributes ATTRIBUTES = ModFileDiscoveryAttributes.DEFAULT;

    private final FabricModJsonFileReader reader = new FabricModJsonFileReader();

    @Test
    void testGeneratedJarWithEntrypointIsDiscoveredAsMod(@TempDir Path root) throws IOException {
        Path jar = generatedJar(root, null, false, """
            "entrypoints": { "main": ["%s"] },
            """.formatted(MAIN_ENTRYPOINT));

        try (JarContents contents = JarContents.ofPath(jar)) {
            IModFile mod = reader.read(contents, ATTRIBUTES);
            assertNotNull(mod);
            assertEquals(IModFile.Type.MOD, mod.getType());
            assertEquals("loom_generated", mod.getModInfos().getFirst().getModId());
            Object metadata = mod.getModFileInfo().getFileProperties().get(LaunchpadImpl.FABRIC_METADATA);
            assertTrue(metadata instanceof LoaderModMetadata, "Expected Fabric loader metadata, got " + metadata);
            var entrypoints = ((LoaderModMetadata) metadata).getEntrypoints("main");
            assertEquals(MAIN_ENTRYPOINT, entrypoints.getFirst().getValue());
        }
    }

    @ParameterizedTest
    @CsvSource({
        ">=0.18, true",
        ">=0.20.1, true",
        ">=0.20.2, false"
    })
    void testDeclaredFabricLoaderMinimumAgainstRuntime(String requirement, boolean supported, @TempDir Path root)
        throws IOException {
        Path jar = generatedJar(root, null, false, """
            "entrypoints": { "main": ["%s"] },
            "depends": { "fabricloader": "%s" },
            """.formatted(MAIN_ENTRYPOINT, requirement));

        try (JarContents contents = JarContents.ofPath(jar)) {
            IModFile mod = reader.read(contents, ATTRIBUTES);
            assertNotNull(mod);
            ForgeFeature.Bound bound = mod.getModInfos().getFirst().getForgeFeatures().stream()
                .filter(feature -> feature.featureName().equals("fabricLoader"))
                .findFirst().orElseThrow();
            assertEquals(supported, ForgeFeature.testFeature(Dist.DEDICATED_SERVER, bound));
        }
    }

    @ParameterizedTest
    @CsvSource({
        ">=0.18,",
        ">=0.19.5, 0.17.4",
        ">=0.20, 0.17.5"
    })
    void testMixinBehaviorUsesTheDeclaredMinimum(String requirement, @Nullable String expected, @TempDir Path root)
        throws IOException {
        Path jar = generatedJar(root, null, false, """
            "mixins": ["loom-generated.mixins.json"],
            "depends": { "fabricloader": "%s" },
            """.formatted(requirement));

        try (JarContents contents = JarContents.ofPath(jar)) {
            ModFile mod = (ModFile) reader.read(contents, ATTRIBUTES);
            var version = mod.getMixinConfigs().getFirst().behaviorVersion();
            assertEquals(expected, version == null ? null : version.toString());
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "\"accessWidener\": \"loom-generated.classtweaker\",",
        "\"mixins\": [{ \"config\": \"client.mixins.json\", \"environment\": \"client\" }],",
        "\"mixins\": [{ \"config\": \"server.mixins.json\", \"environment\": \"server\" }],",
        "\"languageAdapters\": { \"example\": \"test.ExampleAdapter\" },",
        "\"jars\": [{ \"file\": \"META-INF/jars/child.jar\" }],"
    })
    void testGeneratedJarWithOtherModBehaviorIsDiscoveredAsMod(String extraMetadata, @TempDir Path root)
        throws IOException {
        Path jar = generatedJar(root, null, false, extraMetadata);

        try (JarContents contents = JarContents.ofPath(jar)) {
            IModFile mod = reader.read(contents, ATTRIBUTES);
            assertNotNull(mod);
            assertEquals(IModFile.Type.MOD, mod.getType());
            assertEquals("loom_generated", mod.getModInfos().getFirst().getModId());
        }
    }

    @Test
    void testPlainGeneratedJarRemainsALibrary(@TempDir Path root) throws IOException {
        Path jar = generatedJar(root, null, false, "");

        try (JarContents contents = JarContents.ofPath(jar)) {
            IModFile library = reader.read(contents, ATTRIBUTES);
            assertNotNull(library);
            assertEquals(IModFile.Type.LIBRARY, library.getType());
            assertTrue(library.getModInfos().isEmpty());
        }
    }

    @Test
    void testManifestModTypeOverridesInferredLibrary(@TempDir Path root) throws IOException {
        Path jar = generatedJar(root, IModFile.Type.MOD, false, "");

        try (JarContents contents = JarContents.ofPath(jar)) {
            IModFile mod = reader.read(contents, ATTRIBUTES);
            assertNotNull(mod);
            assertEquals(IModFile.Type.MOD, mod.getType());
            assertEquals("loom_generated", mod.getModInfos().getFirst().getModId());
        }
    }

    @ParameterizedTest
    @CsvSource({
        "LIBRARY, false",
        "GAMELIBRARY, false",
        "LIBRARY, true",
        "GAMELIBRARY, true"
    })
    void testFactoryTypeOverridesManifestAndManifestOverridesInference(
        IModFile.Type manifestType, boolean loomRemap, @TempDir Path root
    ) throws IOException {
        Path jar = generatedJar(root, manifestType, loomRemap, """
            "entrypoints": { "main": ["%s"] },
            "mixins": ["loom-generated.mixins.json"],
            """.formatted(MAIN_ENTRYPOINT));

        try (JarContents contents = JarContents.ofPath(jar)) {
            IModFile declared = reader.read(contents, ATTRIBUTES);
            assertNotNull(declared);
            assertEquals(manifestType, declared.getType());
            assertTrue(declared.getModInfos().isEmpty());

            IModFile mod = FabricModFactory.createModFile(contents, ATTRIBUTES, IModFile.Type.MOD).getOrThrow();
            assertEquals(IModFile.Type.MOD, mod.getType());
            assertEquals("loom_generated", mod.getModInfos().getFirst().getModId());
            assertEquals(List.of("loom-generated.mixins.json"),
                ((ModFile) mod).getMixinConfigs().stream().map(MixinConfig::config).toList());

            for (var type : List.of(IModFile.Type.LIBRARY, IModFile.Type.GAMELIBRARY)) {
                IModFile library = FabricModFactory.createModFile(contents, ATTRIBUTES, type).getOrThrow();
                assertEquals(type, library.getType());
                assertTrue(library.getModInfos().isEmpty());
            }
        }
    }

    private static Path generatedJar(
        Path root, @Nullable IModFile.Type declaredType, boolean loomRemap, String extraMetadata
    ) throws IOException {
        Path jar = root.resolve("loom-generated.jar");
        String metadata = """
            {
              "schemaVersion": 1,
              "id": "loom_generated",
              "version": "1.0.0",
              %s
              "custom": { "fabric-loom:generated": true, "launchpad:compatible": true }
            }
            """.formatted(extraMetadata);
        try (var out = new JarOutputStream(Files.newOutputStream(jar))) {
            if (declaredType != null) {
                Manifest manifest = new Manifest();
                Attributes attributes = manifest.getMainAttributes();
                attributes.put(Attributes.Name.MANIFEST_VERSION, "1.0");
                attributes.putValue("Fabric-Loom-Remap", Boolean.toString(loomRemap));
                attributes.putValue("FMLModType", declaredType.name());
                out.putNextEntry(new JarEntry(JarFile.MANIFEST_NAME));
                manifest.write(out);
                out.closeEntry();
            }
            out.putNextEntry(new JarEntry("fabric.mod.json"));
            out.write(metadata.getBytes(StandardCharsets.UTF_8));
            out.closeEntry();
        }
        return jar;
    }
}
