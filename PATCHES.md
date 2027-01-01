# Arcadia changes to Tessellate

Minecraft 1.21.1 · NeoForge. Fork delta against upstream [1.4.5](https://github.com/ColinVaughn/Tessellate/releases/tag/v1.4.5) (fc5e90c), through 1.4.5-arcadia.13. This index covers the Arcadia changes, excluding inherited upstream features. The portal integration targets Immersive Portals Revamped 2.10.8. The dragon visuals, ride camera, Aether converter and follower AI live in [Arcadia Patches](https://github.com/GL33P-0R4NG3/arcadia-mechanica-patches/blob/main/PATCHES.md). Search the source for each ID. See [compatibility patches](docs/compat-patches.md) for the upstream patch system.

Upstream disables parallel entity tracking when it detects `immersive_portals_core` or `vmp` in `CompatRuntime.init`. This leaves regional ticking available. Keep that safeguard when testing cross-dimensional visibility.

**.13 verification** — 913 tests passed and four skipped, including a pass against Create 6.0.10 for the railway matcher. A disposable NeoForge 21.1.268 server with Immersive Portals Revamped 2.10.8, Arcadia Patches 0.8.40, Lithium, C2ME and ServerCore started two workers, reported parallel ticking active and shut down cleanly. Both .12 and .13 logged dedicated-server class errors for Options and LevelRenderer. The smoke test did not cover connected players, portal traversal, OPAC, Sepals or a full pack.

| ID | First build | Affected versions | Scope |
|---|---|---|---|
| TS-SEPALS-02 | 1.4.2-arcadia.12 | Sepals 1.0.15 | NeoForge region workers |
| TS-SEPALS-01 | 1.4.2-arcadia.11 | Sepals 1.0.15 | NeoForge host |
| TS-OPAC-02 | 1.4.2-arcadia.10 | Open Parties and Claims 0.34.1 | NeoForge host |
| TS-OPAC-01 | 1.4.2-arcadia.9 | Open Parties and Claims 0.34.1 | NeoForge host |
| TS-PORTAL-01 | 1.4.2-arcadia.4 | Immersive Portals Revamped 2.10.8 | NeoForge server |
| TS-CREATE-01 | 1.4.2-arcadia.4 | Create 6.0.10 | Shared Create compatibility module |
| TS-CREATE-02 (retired in .13) | 1.4.2 local | Create × Simulated 1.3.3 | Shared module |
| TS-PORTAL-02 | 1.4.2-arcadia.1 | Portal broadcasts and attachment sync | NeoForge host |
| TS-PORTAL-03 | 1.4.2-arcadia.2 | Portal cleanup | NeoForge host |
| TS-PORTAL-04 | 1.4.2-arcadia.3 | Portal section traversal | Shared storage |
| TS-PORTAL-05 | 1.4.2-arcadia.8 | Immersive Portals Revamped 2.10.8 deferred crossings | NeoForge host |
| TS-PORTAL-06 | Local config on 1.4.2-arcadia.8 | Immersive Portals Revamped 2.10.8 and ender pearls | Host config only |

## TS-SEPALS-02 · Dropped item merging

**1.4.2-arcadia.12 · NeoForge region workers · Sepals 1.0.15**

Sepals collects merge candidates in a single fastutil map per level. Concurrent writes during a snapshot can fail inside BoxedItemEntities.entities and force serial ticking until restart. Even a concurrent map would expose distant items to other workers before the bounds check.

SepalsItemMergeMixin intercepts the BoxedItemEntities default methods on region workers. Sepals passes its local query result to setEntities and immediately calls entities. SepalsItemCandidates hands that same list back once, clearing the thread-local reference before callbacks. Workers skip shared invalidation because the next query starts fresh. This keeps the Sepals merge loop, with local query order instead of hash order. Main-thread behavior and the enableSepalsItemMerge setting stay unchanged.

**Recheck** — Verify setEntities and entities remain adjacent in getBoxedEntities and no other worker calls access the shared map. Confirm the mixin loads into BoxedItemEntities in debug.log. Drop matching stacks in two distant ticking regions and check that both merge locally, totals stay correct and no serial fallback appears. If serial fallback recurs, disable enableSepalsItemMerge and restart. Retire when Sepals isolates merge candidates by query.

## TS-SEPALS-01 · Villager task randomness

**1.4.2-arcadia.11 · NeoForge host · Sepals 1.0.15**

Concurrent villagers could call `WeightedList$Entry.getShuffledOrder` on different workers, trip the shared LegacyRandomSource guard and force serial ticking for the session. Since .13, SepalsWeightedRandomMixin uses `@ModifyExpressionValue` to replace the unseeded factory result in the entry class initializer with a ThreadLocalRandomSource. This lets other mixins wrap the factory call. Sepals keeps its weighting formula. This applies to every user of this Sepals list, independently of the level random setting. It does not change terrain generation.

**Recheck** — SepalsRandomTest compares six independent streams and the original thread. An isolated check applied the compiled redirect in memory to Sepals 1.0.15 and completed 120,000 shuffles across six threads. This did not exercise the Minecraft mixin loader. After updates verify the initializer still calls RandomSource.create exactly once. The optional injection skips a missing call. With enableSepalsVillager on, keep two distant villages ticking and check /tessellate compat and the server log for serial fallback. Retire when Sepals isolates or replaces this generator. In-game verification pending.

## TS-OPAC-02 · Queued OPAC checks

**1.4.2-arcadia.10 · NeoForge host · Open Parties and Claims 0.34.1**

OpacProtectionMixin uses ClaimChecks and MainThreadCalls to run OPAC's explosion, mob griefing and entity block destruction decisions on the server thread. Worker ticks wait for their own answers. OPAC reads current claims and permissions when handling each request. No separate cache, permission history or global ordering is required. Explosion candidates are copied so a refused request cannot later change the live lists. Refused or failed worker checks deny the action and warn at increasing intervals. OpacPickupMixin separates worker pickup context from OPAC's global item flag. Main-thread checks remain native.

The .9 automatic entity pins are gone. Explicit mainThreadEntities entries still apply. The normal missing-chunk and cross-region explosion rules remain. This covers the named OPAC hooks only. Mods that bypass them need separate review.

**Recheck** — Confirm TS-OPAC-02 at startup. In a disposable world with mobGriefing enabled compare claimed, unclaimed and boundary blasts, Enderman pickup/placement and normal item pickup. Change permissions and repeat. Monitor denied-request warnings and tick latency. Retire when OPAC supports worker-side calls natively.

## TS-OPAC-01 · Claim protection (superseded by TS-OPAC-02)

**1.4.2-arcadia.9 · NeoForge host · Open Parties and Claims 0.34.1**

OPAC's ServerLevelHelper declines off-thread requests before its explosion filter sees the block and entity lists. With openpartiesandclaims loaded, TessellateNeoForge registers vanilla creepers, primed TNT and Endermen through the main-thread type API. ServerLevelExplosionMixin routes other worker calls to ServerLevel.explode through CrossRegionExplosions and the global compatibility queue. OPAC decides what the explosion affects. No claim data is copied. A deferred caller receives the same empty immediate result as upstream's missing-chunk path. Custom destruction outside ServerLevel.explode and other mob griefing are outside this patch.

**Recheck** — Confirm TS-OPAC-01 in the startup log and the three types in /tessellate compat. In a disposable world compare creeper blasts inside, outside and across a claim edge with mobGriefing on. Check Enderman placement, primed TNT and a modded blast. Retire when OPAC can safely filter worker events or Tessellate provides equivalent native support.

## TS-PORTAL-01 · Direct tracker broadcasts

Falling sand and gravel called ChunkMap.broadcast directly on region workers, bypassing the existing ServerChunkCache checks. Immersive Portals reported unsafe PacketRedirection. [PortalChunkMapMixin](neoforge/src/main/java/org/texboobcat/tessellate/neoforge/mixin/PortalChunkMapMixin.java) defers direct sends via PortalPackets before tracker lookup. Falling blocks discard themselves immediately after the landing packet, so those updates mark the block position for a normal chunk watcher flush. No portal nearby is required.

PortalPacketsTest verified queue ordering and simulated discard timing. Live packet delivery remains unverified. Reproduce with falling sand on a region worker while another client watches. Verify both clients see the landing without ghost blocks, duplicate packets or thread warnings. Retire only this mixin and its NeoForge registration if upstream covers direct calls and handles discarded entities. Retain the cache and attachment guards unless independently superseded.

## TS-CREATE-01 · RailwaySavedData allocations

Create 6.0.10 initializes three maps twice. The modded class showed ten HashMap allocations instead of six, so the former count check rejected the entire patch. The source of the additional four allocations is unconfirmed. [CreatePatches.railwayMaps](common/src/main/java/org/texboobcat/tessellate/compat/create/CreatePatches.java) matches writes to trackNetworks, signalEdgeGroups and trains in the constructor and load method. All six assignments must match before any edit applies. Other allocations remain unchanged.

RailwayMapsTest passed against the installed Create JAR, a synthetic ten-map fixture and an incomplete fixture. Set ARCADIA_CREATE_JAR to the Create JAR path to run the optional real-class case. On a test server load existing railways, operate trains across regions, save and reopen. Check railway-data.shared-maps applied. Revisit on Create or railway add-on updates. Retire the custom matcher only after upstream supports the extra allocations or Create supplies safe maps itself.

## Create integration

### TS-CREATE-02 · Create 6.0.10 × Simulated 1.3.3

**1.4.2 local · Shared**

**Retired in 1.4.5-arcadia.13.** Upstream now handles redirected lookups through a bridge that preserves the receiver. The fork retains the regression tests and package visibility for the test fixture.

Original change (44ceaa0) recognizes Simulated's redirected capacity and stress lookups as well as ordinary Create calls. Checks the known kinetic member instead of issuing a cross-region block lookup.

**Recheck** — Run CreateKineticNetworkTest with plain and redirected layouts. Recheck secondary blocks and broken networks.

[CreatePatches](common/src/main/java/org/texboobcat/tessellate/compat/create/CreatePatches.java)

## Portal integration

### TS-PORTAL-02 · Immersive Portals Revamped × NeoForge

**1.4.2-arcadia.1 · Host**

cd649da. Defers ServerChunkCache broadcasts and synced attachment sends from region workers before viewer lookup. Uses the originating region's completion boundary. TS-PORTAL-01 covers the separate direct ChunkMap route.

**Recheck** — Run PortalPacketsTest. Check swings, equipment, attachments and spectator updates across dimensions. Retire when all affected sends preserve their destination on the level thread.

[PortalPackets](common/src/main/java/org/texboobcat/tessellate/compat/portals/PortalPackets.java) · [PortalBroadcastMixin](neoforge/src/main/java/org/texboobcat/tessellate/neoforge/mixin/PortalBroadcastMixin.java) · [PortalAttachmentMixin](neoforge/src/main/java/org/texboobcat/tessellate/neoforge/mixin/PortalAttachmentMixin.java)

### TS-PORTAL-03 · Immersive Portals Revamped cleanup

**1.4.2-arcadia.2 · Host**

4d4a623. Routes off-thread cleanup to the server and queues nested requests outside iteration. Includes local portal entities in cleanup queries and excludes global portals from the extra list.

**Recheck** — Run PortalCleanupTest and test lighting, breaking and relighting adjacent portals. Remove when upstream serializes reentrant cleanup and reliably finds local portals.

[PortalCleanup](common/src/main/java/org/texboobcat/tessellate/compat/portals/PortalCleanup.java) · [PortalCleanupMixin](neoforge/src/main/java/org/texboobcat/tessellate/neoforge/mixin/PortalCleanupMixin.java) · [PortalEntityMixin](neoforge/src/main/java/org/texboobcat/tessellate/neoforge/mixin/PortalEntityMixin.java)

### TS-PORTAL-04 · Immersive Portals Revamped × regional storage

**1.4.2-arcadia.3 · Host**

df6d884. Routes ip_traverseSectionInBox through the region-backed entity sections. The inherited vanilla section map is empty under sharding, which could leave portal views stuck loading.

**Recheck** — Check remote loading, first traversal, bounds crossing negative coordinates and return trips. Remove only when upstream queries the sharded sections directly.

[RegionShardedEntityStorage](common/src/main/java/org/texboobcat/tessellate/region/RegionShardedEntityStorage.java)

### TS-PORTAL-05 · Deferred portal crossings

**1.4.2-arcadia.8 · Host · Immersive Portals Revamped 2.10.8**

A cow, a skeleton or a dropped item can cross the plane without starting a transfer when regional ticks are asynchronous. A successful skeleton transfer was recorded on the server thread. The failed attempts were not directly traced. The suspected timing gap is between the normal level-end scan and the server-end reset of the pending portal list.

A portal that ticks during main-thread replay requests one native scan per affected level at the end of the batch. The replay already requires idle workers. No extra worker barrier, entity search, teleport override or cooldown change is introduced. IPR consumes its own pending portals and still controls eligibility, queueing and transfer. The five transfer diagnostics from the investigation are available through Tessellate/PortalDebug at DEBUG.

**Verification** — PortalScanBatchTest covers ordering, multiple levels, duplicate and nested requests, unsafe batches and failed scans. In-game verification is pending. With async region loops enabled, push a cow and drop items through a stationary portal from both directions. Repeat after cooldown and check the same entity UUID in both dimensions. Check that the ordinary player path is unchanged. Repeat without Arcadia Patches to separate native crossings from the follower retry.

**Retire** when Tessellate replays each portal before the native level scan or IPR handles arrivals after that scan. Recheck the invoker signature and queue reset order after IPR updates.

[Portal tick](neoforge/src/main/java/org/texboobcat/tessellate/neoforge/mixin/PortalEntityMixin.java) · [Native scan](neoforge/src/main/java/org/texboobcat/tessellate/neoforge/mixin/PortalCrossingsAccessor.java) · [Batch](common/src/main/java/org/texboobcat/tessellate/compat/portals/PortalScanBatch.java) · [Replay](common/src/main/java/org/texboobcat/tessellate/region/DeferredMainThreadWork.java)

### TS-PORTAL-06 · Ender pearl player transfers

**Local profile workaround · Host configuration only · No JAR change**

With NeoForge 21.1.268 and Immersive Portals Revamped 2.10.8, a cross-dimensional pearl hit ran player transfer and IPLevelAttachments.sendAll on a Tessellate region worker. A later portal crossing failed in onUnloadEntity with a missing tracker. The causal link to the missing tracker is suspected.

Add `minecraft:ender_pearl` to the existing `[compatibility].mainThreadEntities` list in the host's `config/tessellate-common.toml`. Preserve existing entries. This routes the complete pearl tick through CompatibilityTicks and RegionTurn.deferTick, including impact and removal. Loaded stasis chambers can keep global replay work pending every tick. No chunk tickets or new owner rules are added.

**Recheck** — Confirm the config in `/tessellate compat`. Test same-dimension and cross-dimensional throws, ordinary follow-up portal crossings and delayed release from a loaded stasis chamber. Check the server thread in logs and compare tick times with loaded chambers. In-game verification pending. Remove this override once the impact and player transfer run safely as a unit without forcing idle pearl ticks onto the main thread.

## Maintenance

Keep stable IDs in this file and by the affected code. Include first build, exact affected versions, reproduction, changes, verified tests, untested behavior and a retirement condition. Retain retired IDs with their final version. Before contributing upstream, reproduce with the smallest mod set and redact player and server identifiers.
