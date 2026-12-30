# Launchpad

> [!WARNING]
> 本分支新增与修改的代码几乎全部由 OpenAI Codex 编写。维护者仅提供思路、设计需求和工程化使用 AI，
> 无法完整审查所有生成的代码。如果你介意，请勿使用此构建。

[English](README.md)

Launchpad 让模组作者可以按照 Fabric 的惯例为 NeoForge 开发。本分支适用于 **Minecraft 26.3**、
**NeoForge 26.3.0.119 或更高的 26.3 版本**和 **Java 25**。`1.11.1+26.3` 版本未发布到公共 Maven 仓库。

## 使用

把 `launchpad-1.11.1+26.3-full.jar` 放进 NeoForge 实例的 `mods` 文件夹。如果模组需要 Fabric API，请使用配套的
[Forgified Fabric API `0.163.0+26.3+5.0.0-bf.2`](https://github.com/XiaoNetwork-Astral/ForgifiedFabricAPI/tree/neoforge/26.3)。
不要把供编译使用的 Launchpad JAR 放进 `mods`，也不要另外安装 Fabric Loader：完整 JAR 已包含回移
Fabric Loader 0.20.1 的 [Forgified Fabric Loader](https://github.com/XiaoNetwork-Astral/ForgifiedFabricLoader/tree/neoforge/26.3)。

Launchpad 只加载作者主动声明兼容的 Fabric 模组。它读取 `fabric.mod.json`、运行 Fabric 入口点，并支持
Class Tweaker（包括 Access Widener）和内嵌 JAR 依赖。它不会重写模组代码或修复不兼容的 Mixin；如需通用
Fabric 模组兼容性，请使用 [Connector](https://github.com/XiaoNetwork-Astral/Connector)；如需直接控制 NeoForge 行为，请考虑原生移植。

在 ModDevGradle 项目中使用配套的 Launchpad 本地构建。构建此项目时，传入与下方构建相同的、
指向独立暂存仓库的 `-Dmaven.repo.local` 路径，不要混用不同构建的产物，即使版本号相同。
在 `build.gradle.kts` 中添加以下内容：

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

Gradle 根据本地暂存的模块元数据为编译选择 API JAR，为运行时选择完整 JAR。公开 API 位于 `org.sinytra.launchpad.api`。

### 声明模组兼容

在 `fabric.mod.json` 的 `custom` 对象中添加 `"launchpad:compatible": true`：

```json
{
  "custom": {
    "launchpad:compatible": true
  }
}
```

Launchpad 会把模组 ID 和依赖 ID 中的连字符改为下划线，同时保留原始模组 ID 作为别名。如果你的 ID 已符合 NeoForge
规则，可以在 `custom` 中设置 `"launchpad:normalize": false`。也可以在 `custom` 中设置 `"launchpad:overrides"`
对象，指定在 NeoForge 上要覆盖的 Fabric 元数据字段。

可以为模组添加占位用的 `META-INF/neoforge.mods.toml`，让未安装 Launchpad 的用户看到依赖缺失提示。除占位模组的
声明外，请添加以下内容，并将 `your_mod_id` 替换为占位模组的 ID：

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

安装 Launchpad 后，它会使用 `fabric.mod.json`，而不是占位元数据。如果模组同时面向 Fabric 和 NeoForge 发布，
请在两个加载器上验证注册、Mixin 和入口点。

## 构建与测试

使用 JDK 25 和全新的独立 Maven 暂存目录。将
[XiaoNetwork-Astral/ForgifiedFabricLoader](https://github.com/XiaoNetwork-Astral/ForgifiedFabricLoader) 和
[XiaoNetwork-Astral/ForgifiedFabricAPI](https://github.com/XiaoNetwork-Astral/ForgifiedFabricAPI) 的 `neoforge/26.3` 分支
检出到 Launchpad 的同级目录，分别命名为 `ForgifiedFabricLoader` 和 `ForgifiedFabricAPI`。在 Launchpad 目录下用 Bash 执行。
在 Windows 上，请用 Git Bash，不要用 PowerShell 或命令提示符：

```bash
staging_repo="$PWD/.gradle/staging-maven"
if [[ $OSTYPE == msys* ]]; then staging_repo="$(pwd -W)/.gradle/staging-maven"; fi
(cd ../ForgifiedFabricLoader && ./gradlew "-Dmaven.repo.local=$staging_repo" build publishToMavenLocal)
(cd ../ForgifiedFabricAPI && ./gradlew "-Dmaven.repo.local=$staging_repo" build publishToMavenLocal)
./gradlew "-Dmaven.repo.local=$staging_repo" build publishToMavenLocal
```

若暂存目录已包含其他构建的产物，请改用新路径。Launchpad 仅从暂存仓库解析
`org.sinytra:forgified-fabric-loader:2.5.91-bf.1+0.20.1+26.3`、
`org.sinytra.forgified-fabric-api:forgified-fabric-api:0.163.0+26.3+5.0.0-bf.2` 及其模块。
测试在无图形界面的 NeoForge 测试服务器中运行，完整 JAR 位于 `build/libs/`。

## 归属与许可

Launchpad 由 [Sinytra](https://github.com/Sinytra/Launchpad)（包括 Su5eD 和其他上游贡献者）创建。本分支基于
[Pandaismyname1 与 zoom-packers](https://github.com/Sinytra/Connector/discussions/2329) 的
[26.3 社区移植](https://github.com/zoom-packers/Launchpad/tree/26.3.x)，由
[BlueFunny](https://github.com/BlueFunny19) 和 [OpenAI Codex](https://openai.com/codex/) 维护。

采用 GNU 通用公共许可证第 3 版（仅限此版本），附带 Classpath Exception v2.0。详见 [LICENSE](LICENSE)。
