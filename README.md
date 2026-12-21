<img src="src/main/resources/assets/fastboot26/icon.png" width="96" alt="fastboot26 logo" />

# FastBoot26

FastBoot26 is a standalone, MIT-licensed client startup-speed optimization mod for **Minecraft 26.3** on **Fabric** (Java 25).

It targets the highest-cost cold-start bottlenecks between process launch and the playable title screen without altering gameplay semantics or breaking compatibility with rendering and resource-pack mods.

## Requirements

- Minecraft `26.3`
- Fabric Loader `>=0.19.5`
- Java `25`
- No Fabric API required

## What It Optimizes

### 1. Early Config & Classpath Indexing
- **Zero-dependency early config** (`config/fastboot26.properties`): Every optimization has an individual toggle (all enabled by default) checked in `FastBootMixinPlugin` before mixins are even applied.
- **O(1) Zip Package Index** (`FastZipPackageIndex`): Indexes classpath `.jar` packages directly via `ZipFile` with guarded loader discovery and automatic fallback so signed jars and Fabric Loader classloading remain untouched.

### 2. Pre-Boot & Registry Bootstrap
- **Fast native directory checks** (`NativeLibrariesBootstrapMixin`): Replaces temporary `.dll` probe-file creation and file-locking in `createAndCheckDirectory` with `Files.createDirectories` and `Files.isWritable`, avoiding synchronous antivirus scans on Windows.
- **Background CrashReport warmup** (`MainCrashPreloadMixin`): Keeps `MemoryReserve.allocate()` synchronous while moving `CrashReport.preload()` system-report formatting onto `Util.backgroundExecutor()`.
- **Canonical wall & fence shapes** (`WallBlockShapesMixin`, `CrossCollisionShapesMixin`): Memoizes identical 162-state `WallBlock` and 16-state `CrossCollisionBlock` `VoxelShape` tables by dimension tuple across ~40 walls and ~33 fences/panes.
- **BlockState cache & occlusion deduplication** (`BlockStateInitCacheMixin`, `BootstrapCleanupMixin`): Fast-paths `Shapes.empty()` / `Shapes.block()` and shares identical `BlockStateBase.Cache` instances and occlusion face arrays across ~28,000 block states during bootstrap, then releases the temporary maps at `Bootstrap.bootStrap()` tail.

### 3. Graphics & Audio Startup
- **Skip default Vulkan probe** (`MinecraftVulkanProbeMixin`): Skips the telemetry-only `VulkanBackend.checkBackendAvailable()` DLL probe when `preferredGraphicsBackend` is `DEFAULT`.
- **Skip redundant OpenGL hidden test window** (`GlDeviceDummyWindowMixin`): Avoids creating and immediately destroying the second `"Minecraft - RenderPearl OpenGL Hidden Test Window"` SDL window inside `GlDevice.<init>`.
- **Keep OpenAL context alive across reloads** (`SoundEngineFastReloadMixin`): Stops active channels and clears/reloads sound buffers without tearing down and reopening the OpenAL device/context when neither the audio device nor directional audio changed, plus optional asynchronous initial `Library.init` behind a readiness guard.

### 4. Font Startup
- **Lazy Unihex loading** (`UnihexLazyDefinitionMixin`, `FontSetLazyUnihexMixin`): Defers reading and parsing `unifont.zip` until a codepoint lookup actually misses earlier bitmap font providers, while preserving the provider's priority slot in `FontSet.activeProviders`.
- **Skip discarded font warmup** (`FontManagerWarmupMixin`): Preserves inserting the fallback provider at index 0 in `FontManager.finalizeProviderLoading` while skipping the 65,536-iteration `Lists.reverse` + discarded `getGlyph()` warmup loop.

### 5. Two-Stage FastTitle Reload
- **Stage-1 FastTitle boot**: During the initial launch reload, stitches only `AtlasIds.GUI` (using valid 16x16 `MissingTextureAtlasSprite` stubs for the other 11 atlases), skips parsing 7,000+ block/item/blockstate model JSONs (baking valid `MissingModels` only), precompiles only core UI/logo/panorama/blit shader pipelines (`PipelineCache.get()` compiles any other pipeline lazily on first use), and defers particle, equipment-asset, paletted-texture, entity-renderer, and block-entity-renderer setup.
- **Seamless Stage-2 promotion barriers**: Automatically promotes to a full Stage-2 reload at the first boundary that needs world assets:
  - Server resource-pack push (`DownloadedPackSource.startReload`) - loads world assets once with the server pack already mounted.
  - Vanilla server join without a resource pack (`ClientConfigurationPacketListenerImpl.handleConfigurationFinished`) - holds `ServerboundFinishConfigurationPacket` until Stage-2 finishes while keeping keep-alives active.
  - Singleplayer world list (`SelectWorldScreen.<init>`) and direct/quick-play world entry (`WorldOpenFlows.openWorld` / `createFreshLevel`).
  - Lazy fallback barriers on `EntityRenderDispatcher.getRenderer`, `BlockEntityRenderDispatcher.getRenderer`, and `ItemModelResolver.appendItemLayers`.

## Safety & Compatibility

- Uses MixinExtras `@WrapMethod` / `@WrapOperation` and `@Inject` exclusively (zero `@Overwrite`s) for clean composability with Sodium and resource-pack optimization mods such as `crppackoptimizer`.
- Stage-1 interceptors run at priority `900` so downstream atlas/model/shader caches never cache lightweight Stage-1 stubs and operate normally during Stage-2.
- Every optimization can be disabled individually in `config/fastboot26.properties` (or globally via `enabled=false`).

## Building

```bash
./gradlew test build
```

The built mod jar is written to `build/libs/fastboot26-<version>.jar`.

## License

MIT License. See [LICENSE](LICENSE).
