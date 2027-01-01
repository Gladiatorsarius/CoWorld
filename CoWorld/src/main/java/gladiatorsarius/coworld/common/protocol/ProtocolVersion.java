package gladiatorsarius.coworld.common.protocol;

public final class ProtocolVersion {
	public static final int V1 = 1;
	/** A transfer unit names the entity groups it carries, and a group's state travels as its own payload. */
	public static final int V2 = 2;
	/**
	 * The version the world transfer belongs to, and the one this build announces. The world manifest, the answer to
	 * it and the parts that follow are offered only to a peer that announced this version, because a peer below it
	 * cannot read them; that gate is the one place the announced number decides what a session carries.
	 */
	public static final int V3 = 3;
	/** The top of the accepted range, which is the version this build announces: see {@link #ANNOUNCED}. */
	public static final int CURRENT = V3;
	/**
	 * The version this build announces in its Hello and writes in its Accept. The two must be the same number or the
	 * client refuses the answer, so both sides read this constant rather than spelling a version out. A peer below
	 * this version is admitted by {@link #isSupported} and then offered no world transfer.
	 */
	public static final int ANNOUNCED = V3;
	public static final String V1_SCHEMA_ID = "coworld-v1";
	/**
	 * The version of the {@code coworld-v1} schema this build writes. It moves when a chunk's canonical bytes or their
	 * interpretation change: entity groups now travel in their own payload and are left out of a chunk's entity list,
	 * and the blocks root now carries one palette-encoded row per non-air section instead of one row per block.
	 */
	public static final int V1_SCHEMA_VERSION = 3;
	/**
	 * The cache-directory format this build writes, which a rejoin compares before it reuses a byte. It moves with the
	 * canonical bytes, exactly as {@code hash_format} does, and it is its own number rather than the schema version:
	 * the schema version names a mapping, and a change to what the capture writes into a mapped field moves this and
	 * the hash format without moving the mapping. It is 4 because a living entity's attribute map is now captured as
	 * its type's full set, which changed every snapshot's canonical bytes.
	 */
	public static final int CACHE_FORMAT_VERSION = 4;

	private ProtocolVersion() {
	}

	/**
	 * Whether this build speaks a peer's protocol. The versions are contiguous, so this is a range: V1 peers are
	 * still accepted because a chunk-only session is unchanged by V2, and V3 is accepted because the accepted range is
	 * what admits a peer at all. The handshake checks this first and the release version second, so a peer of another
	 * release is declined by the release check, not here. Acceptance is not a capability: nothing here promises a
	 * payload the peer announced a version for, and the attestation is gated on the attestation arriving, never on the
	 * announced number. A payload that does need a version is gated where it is offered, as the world transfer is on
	 * V3. Add a version by extending this range, and keep the numbers contiguous.
	 */
	public static boolean isSupported(int protocolVersion) {
		return protocolVersion >= V1 && protocolVersion <= CURRENT;
	}
}
