# Rejoin

## Purpose

Reuse a verified compatible cache after a fresh [handshake](handshake.md), without downloading unchanged chunks again. Cache reuse does not restore the last session's ownership.

## Compatibility

Hello reports the previous cache and its metadata. Reuse requires the same server UUID and world UUID, matching CoWorld and Minecraft versions, matching server execution manifest hashes, matching cache-format version, and intact cached data. Validate every mods/config/runtime file through its execution-manifest hash. Revalidate all player files and mandatory bootstrap data before ticking; a matching cached region does not waive those prerequisites. Missing, corrupt, older-version, or otherwise incompatible caches take [initial sync](sync.md).

### What the client reports, and how it is keyed

The client keeps one compatibility record per cache directory, written only after that directory's execution revision was published and verified, so the record stands for completed content and never for a claim about files nobody checked. It holds the address the join used, the stable server and world UUIDs, the CoWorld and Minecraft versions, the cache and hash format versions, the adapter/schema identity, the revision id, the runtime artifact and the execution manifest.

The address is only the key that finds the record again: before Hello the client knows nothing about the server's identity, so it looks the record up by the address it is joining, with the host lowercased and the default port dropped. An address that names more than one cached world declares nothing, because choosing between them would be a guess. The server then compares the identity, the versions, the schema and the whole manifest with its own and ignores the address entirely, so a wrong address costs a full sync and can never select another world's cache.

Hello carries the record's declaration. A declaration is accepted as the revision the server would have offered only when the server's own freshly built manifest matches it entry for entry; otherwise the server offers its manifest as usual and the ordinary path runs. Accepting it only saves the manifest transfer, never a check: the record was written after a verified publish, the client re-checks that every declared file is still present at its recorded length before declaring, and the launch path hashes the revision again before any of its bytes run. A record that no longer matches its files is not declared at all.

Live CoWorld/protocol incompatibility declines offloading; incompatible cached data only changes the sync path. A cached world played in singleplayer is not authoritative and must pass the same comparison.

## Active area and hashes

The active area is the union of the requested ownership square and the player's current view area in the current dimension, not the sum of the two radii. Both squares are centered on `floor(player_x / 16), floor(player_z / 16)`, including negative coordinates. The ownership radius is `min(client simulation distance, max_ownership_radius)`, before any [session-local TPS reduction](configs.md#performance-and-verification). The view radius is `min(client view distance, server view-distance cap)`, a nonnegative integer number of chunks. A chunk belongs to either square when `abs(dx) <= its radius` and `abs(dz) <= its radius`; include edges and corners. Radius 0 includes the center chunk for view/cache coverage, but still requests no offloading when the ownership radius is 0. These are cache-coverage squares, not a change to vanilla rendering or ownership rules. Recompute them after chunk movement, dimension changes, or either distance changing. Redstone chunks needed for a whole-set handover must also be synced before that transfer.

The active area's ownership-square radius uses the base requested radius for cache coverage, even when TPS reduction makes the effective ownership request smaller. This keeps coverage distinct from current ticking eligibility. Candidate transfers still use the reduced radius and all whole-set/claim restrictions.

1. The client sends one hash for each completed cached chunk in this area, keyed by dimension and chunk X/Z. Use the canonical state encoding below on both sides.
2. The real server compares against a consistent completed-tick snapshot of its authoritative stored chunk state. A matching hash confirms that snapshot/version without resending its payload. A differing hash makes the server send the full chunk; missing chunks use the same initial-sync snapshot path. Cached state is never uploaded to replace the server's version.
3. For both matches and replacements, track changes from the comparison/snapshot boundary and apply them in order. A hash match alone is not proof of remaining current while the world ticks. Use the snapshot/delta and caught-up rules in [sync](sync.md#snapshot-and-delta-ordering).
4. Use the exact [sync queue order](sync.md#deterministic-chunk-order): requested ownership chunks, then the remaining view area, with nearest rings and movement direction ordered deterministically. Once the sub-server is ready, eligible caught-up chunks use [ownership handover](handover.md). Other visible chunks remain cached without becoming owned.

Cached chunks outside the active area stay lazy and can be stale. Hash-check them before they enter active use as the player approaches. A changed chunk needs a fresh snapshot, not an assumption that the server retained all deltas since the last session.

## Canonical chunk hash, format 1

Compute SHA-256 over the uncompressed bytes of one canonical compound value defined below. Send the 32 digest bytes; a text diagnostic uses exactly 64 lowercase hexadecimal characters. This is a content hash, not a hash of region-file bytes, compression output, runtime object addresses, or a transport packet.

The root has these fields, including empty collections:

- `hash_format`: Int value 3. The family name above stays `format 1`, the way the schema id stays `coworld-v1`: this value moves when the canonical bytes or their interpretation change. It moved when an entity group's members stopped travelling inside a chunk's entity list, and it moved again when `blocks` stopped carrying one row per block and started carrying one palette-encoded row per section that holds a non-air block.
- `dimension`: String containing the full namespaced dimension identifier.
- `chunk_x`, `chunk_z`: Int chunk coordinates.
- `blocks`: List of compounds `{y: Int, palette: List, data: LongArray}` for every 16-high section of the dimension's build height that holds at least one non-air block, in ascending `y`. A section the list does not name is entirely air; a section it names holds at least one non-air cell, air being `minecraft:air`, `minecraft:cave_air` or `minecraft:void_air`, so a row whose palette names only those is refused. `y` is the absolute Y of the section's bottom, so it is a multiple of 16 inside the build height.
  - `palette` is a nonempty list of `{state: String, properties: Compound}` entries, one per distinct block state the section holds, using full namespaced block identifiers and property values as strings. Entries are ordered by the canonical key: the state name, then each property name and value in name order. The order therefore follows the section's content, never the native palette's history, and the same section encodes identically on both endpoints.
  - `data` packs one palette index per cell, in the canonical `(y, z, x)` order the old per-block rows used, least-significant-bit first and without straddling two longs: with `bits = ceil(log2(palette size))` - zero for a palette of one entry, which carries no `data` - and `perLong = floor(64 / bits)` indices to a long, cell `i` sits at `(i % perLong) * bits` in long `i / perLong`, and every bit past the last cell of every long is zero, which is more than the last long whenever `bits` does not divide 64. Its length is `ceil(4096 / perLong)`. A palette of one entry carries no `data` at all: every cell holds that entry.
  - Every palette entry must be used by a cell, every index must be inside the palette, and the palette order and `data` length are fixed by the palette size, so one section has exactly one accepted encoding. Do not hash runtime registry numbers.
- `block_entities`: List of compounds `{x: Int, y: Int, z: Int, data: Compound}` with absolute coordinates and complete saved/transferable data, sorted by `(y, z, x)`.
- `entities`: List of compounds `{uuid: ByteArray, data: Compound}`. UUID is exactly 16 bytes, most-significant byte first; data is the complete transferable entity state, including type, position, rotation, velocity, health, inventory, effects, AI state, and rider/passenger/leash references. Sort top-level entities by unsigned 128-bit UUID; encode relationship references by UUID and retain meaningful passenger order. Include each non-player entity once: a singleton in its position chunk, or all members of a riding/leash group in its lead's position chunk under [entity handover](entity-handover.md#related-entities-and-block-references). A trailing member's physical chunk must not duplicate it. Include player state once in the player's position chunk under its separate player authority, never as a duplicated non-player group member.
- `block_ticks`, `fluid_ticks`: Lists of compounds `{target: String, x: Int, y: Int, z: Int, due_tick: Long, priority: Int, order: Long}`. Target is the full namespaced block/fluid identifier, position is absolute, and order is the simulation's execution-order key. Preserve execution order, including equal-time ordering; do not replace absolute due ticks with time-to-arrival or discard ordering keys.
- `redstone`, `random`: Compounds holding the complete additional transferable redstone and random-generator continuation state. Blocks/block entities remain present even when they also carry redstone data.
- `mod_data`: Compound keyed by full namespaced mod-data identifier, containing all mod-provided state needed to restore the chunk and its simulation.
- `extra`: Compound containing all other transferable chunk snapshot fields, including biomes, lighting, heightmaps, chunk status, and persistent chunk metadata where present. Use namespaced registry identifiers instead of local numeric registry IDs. Do not omit a field merely because it is absent from the list above.

Use the same complete-state snapshot adapters on the client and server. Missing required state, an unsupported mod-state type, or an unknown hash format makes the cache entry unusable; do not silently hash a partial chunk. Changing this schema or an adapter's state representation requires a new hash/cache-format version. A matching execution manifest is still required. Fields in `data`, `mod_data`, and `extra` retain their schema-defined types and list order.

Canonical values use these type tags: Byte=1, Short=2, Int=3, Long=4, Float=5, Double=6, ByteArray=7, String=8, List=9, Compound=10, IntArray=11, LongArray=12. Each value starts with its one-byte tag, followed by:

- Byte/Short/Int/Long: respectively 1/2/4/8 bytes, signed two's-complement, big-endian.
- Float/Double: respectively 4/8 bytes, big-endian IEEE-754 bits as stored. Preserve signed zero and NaN payload bits; do not stringify or round numbers.
- String: unsigned 32-bit big-endian UTF-8 byte length, then those bytes, with no terminator or Unicode normalization. Reject invalid Unicode rather than replacing characters.
- ByteArray: unsigned 32-bit big-endian element count, then raw bytes. IntArray/LongArray: the same count prefix, then 4/8-byte signed big-endian elements, with no per-element tag.
- List: unsigned 32-bit big-endian element count, then each complete tagged value in order. Preserve order except for the explicitly sorted root lists above. An empty list has count 0 and no element-type byte.
- Compound: unsigned 32-bit big-endian entry count, then entries sorted by unsigned lexicographic UTF-8 key bytes. Each entry is its key encoded as a String payload without a tag, then its complete tagged value. Reject duplicate keys. An empty compound has count 0; no end tag or root name is written.

A value/count that cannot be represented by these rules is not hashable in format 1. There is no whitespace, padding, compression header, or other framing in the hash input. Exclude server/session IDs, transport headers, packet sequence numbers, chunk versions, owner generations, and snapshot-boundary tick envelopes. Include tick values that are part of simulation state, such as scheduled due ticks. Hash the same completed-state boundary on both sides; retain its tick/version alongside the digest for catch-up, not inside the content envelope.

## Snapshot adapter schema status

Format 1 above remains the normative canonical byte encoding and root-field contract. The native adapter mapping and its versioned manifest are specified in [adapter](adapter.md); both endpoints must use the same adapter/schema identity alongside the hash/cache-format versions and the matching mod manifest, carried in cache compatibility metadata. Unsupported or mismatched adapters make the affected state ineligible for hashing, cache reuse and offloading; full sync cannot fix an unsupported state mapping. A representation change requires a new adapter/schema identity and hash/cache-format version. No implementation-ready adapter version is implied by the label format 1.
