# Launchpad

> [!WARNING]
> Almost all code added or changed on this branch was written by OpenAI Codex. The maintainer provides the ideas,
> requirements, and engineering workflow for using AI but cannot fully review all generated code. If that is
> unacceptable to you, do not use this build.

[简体中文](README.zh.md)

Launchpad lets mod authors develop for NeoForge using Fabric conventions. This fork targets **Minecraft 26.3**,
**NeoForge 26.3.0.119 or later on 26.3**, and **Java 25**. Version `1.11.1+26.3` is not published to a public
Maven repository.

## Use

Install `launchpad-1.11.1+26.3-full.jar` in the NeoForge `mods` folder. Use
[Forgified Fabric API `0.163.0+26.3+5.0.0-bf.2`](https://github.com/XiaoNetwork-Astral/ForgifiedFabricAPI/tree/neoforge/26.3)
if your mods need it. Do not install the thin Launchpad JAR or add a separate Fabric Loader: the full JAR
already contains [Forgified Fabric Loader](https://github.com/XiaoNetwork-Astral/ForgifiedFabricLoader/tree/neoforge/26.3)
with the Fabric Loader 0.20.1 backport.

Launchpad only loads Fabric mods whose authors explicitly opt in. It reads `fabric.mod.json`, runs Fabric
entrypoints, and supports Class Tweakers (including Access Wideners) and nested JAR dependencies. It does not
rewrite mod code or fix incompatible Mixins; use [Connector](https://github.com/XiaoNetwork-Astral/Connector) for general
Fabric mod compatibility, or maintain a native NeoForge port when you need direct control.

For a ModDevGradle project, use the matching local Launchpad build. Pass the same isolated `-Dmaven.repo.local`
path to the consumer as to the builds below; do not mix artifacts from different builds, even at the same version.
Add the following to `build.gradle.kts`:

```kotlin
repositories {
    exclusiveContent {
        forRepository { mavenLocal() }
        filter {
            includeGroup("org.sinytra.launchpad")
            includeModule("org.sinytra", "forgified-fabric-loader")
        }
    }
}

dependencies {
    implementation("org.sinytra.launchpad:launchpad:1.11.1+26.3")
}
```

Gradle uses the locally staged module metadata to select the thin API artifact for compilation and the full JAR at
runtime. The public API is in `org.sinytra.launchpad.api`.

### Opt your mod in

Add `"launchpad:compatible": true` to the `custom` object in `fabric.mod.json`:

```json
{
  "custom": {
    "launchpad:compatible": true
  }
}
```

Launchpad normalizes hyphens to underscores in mod IDs and dependency IDs and keeps the original mod ID as an
alias. Set `"launchpad:normalize": false` inside `custom` if you already provide NeoForge-compatible IDs. You can
also put a `"launchpad:overrides"` object inside `custom` to override Fabric metadata fields on NeoForge.

You can include placeholder `META-INF/neoforge.mods.toml` metadata so users see a missing-dependency message if
they install your mod without Launchpad. In addition to your placeholder mod declaration, include the following
and replace `your_mod_id` with that mod's ID:

```toml
[properties]
"launchpad:placeholder" = true

[[dependencies.your_mod_id]]
modId = "launchpad"
type = "required"
versionRange = "[1.11.1+26.3]"
ordering = "NONE"
side = "BOTH"
```

When Launchpad is installed, it uses `fabric.mod.json` instead of the placeholder. Check your mod's registration,
Mixins, and entrypoints on both loaders if you distribute it for both.

## Build and test

Use JDK 25 and a fresh, dedicated Maven staging directory. Check out the `neoforge/26.3` branches of
[XiaoNetwork-Astral/ForgifiedFabricLoader](https://github.com/XiaoNetwork-Astral/ForgifiedFabricLoader) and
[XiaoNetwork-Astral/ForgifiedFabricAPI](https://github.com/XiaoNetwork-Astral/ForgifiedFabricAPI) next to Launchpad as
`ForgifiedFabricLoader` and `ForgifiedFabricAPI`, respectively. From Launchpad, run the following in Bash
(Git Bash on Windows, not PowerShell or Command Prompt):

```bash
staging_repo="$PWD/.gradle/staging-maven"
if [[ $OSTYPE == msys* ]]; then staging_repo="$(pwd -W)/.gradle/staging-maven"; fi
(cd ../ForgifiedFabricLoader && ./gradlew "-Dmaven.repo.local=$staging_repo" build publishToMavenLocal)
(cd ../ForgifiedFabricAPI && ./gradlew "-Dmaven.repo.local=$staging_repo" build publishToMavenLocal)
./gradlew "-Dmaven.repo.local=$staging_repo" build publishToMavenLocal
```

If that staging directory has artifacts from another build, choose a new path. Launchpad resolves
`org.sinytra:forgified-fabric-loader:2.5.91-bf.1+0.20.1+26.3`,
`org.sinytra.forgified-fabric-api:forgified-fabric-api:0.163.0+26.3+5.0.0-bf.2`, and its modules only from
the staging repository. The tests exercise a headless NeoForge test server. The full JAR is written to `build/libs/`.

## Credits and license

Launchpad was created by [Sinytra](https://github.com/Sinytra/Launchpad), including Su5eD and the upstream
contributors. This branch builds on the [26.3 community port](https://github.com/zoom-packers/Launchpad/tree/26.3.x)
by [Pandaismyname1 and zoom-packers](https://github.com/Sinytra/Connector/discussions/2329). This maintenance
branch is by [BlueFunny](https://github.com/BlueFunny19) and [OpenAI Codex](https://openai.com/codex/).

Licensed under the GNU General Public License v3 only with the Classpath Exception v2.0. See [LICENSE](LICENSE).
