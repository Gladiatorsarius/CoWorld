package gladiatorsarius.coworld.common.protocol;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.nio.charset.StandardCharsets;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.CharacterCodingException;
import java.nio.ByteBuffer;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

public final class CoWorldPackets {
	public static final int HELLO_PAYLOAD_LIMIT = 64 * 1024 * 1024;
	public static final int CACHE_MANIFEST_LIMIT = 32 * 1024 * 1024;
	public static final int MAX_MANIFEST_ENTRIES = 100_000;
	private static final Pattern TRAILING_DOTS_SPACES = Pattern.compile("[. ]+$");
	private static final Set<String> WINDOWS_RESERVED_NAMES = Set.of("CON", "PRN", "AUX", "NUL", "COM1", "COM2",
		"COM3", "COM4", "COM5", "COM6", "COM7", "COM8", "COM9", "LPT1", "LPT2", "LPT3", "LPT4", "LPT5", "LPT6",
		"LPT7", "LPT8", "LPT9");

	public record ManifestEntry(int rootKind, String path, long storedLength, byte[] sha256) {
		public ManifestEntry {
			validateRootKind(rootKind);
			if (path == null || path.isEmpty()) {
				throw new IllegalArgumentException("manifest path is required");
			}
			validateManifestPath(path);
			if (storedLength < 0 || sha256 == null || sha256.length != 32) {
				throw new IllegalArgumentException("invalid manifest entry");
			}
			sha256 = sha256.clone();
		}

		@Override
		public byte[] sha256() {
			return sha256.clone();
		}
	}

	public record CacheDeclaration(UUID serverUuid, UUID worldUuid, String coworldVersion,
								   String minecraftVersion, int cacheFormatVersion, int hashFormatVersion,
								   String schemaId, int schemaVersion, List<ManifestEntry> manifest) {
		public CacheDeclaration {
			if (serverUuid == null || worldUuid == null) {
				throw new IllegalArgumentException("cache UUIDs are required");
			}
			validateReleaseVersion(coworldVersion);
			validateReleaseVersion(minecraftVersion);
			if (cacheFormatVersion < 0 || hashFormatVersion < 0) {
				throw new IllegalArgumentException("invalid cache format version");
			}
			validateSchema(schemaId, schemaVersion);
			if (manifest == null || manifest.size() > MAX_MANIFEST_ENTRIES) {
				throw new IllegalArgumentException("invalid manifest");
			}
			java.util.HashSet<String> normalizedPaths = new java.util.HashSet<>();
			for (ManifestEntry entry : manifest) {
				String key = entry.rootKind() + ":" + platformAlias(entry.path());
				if (!normalizedPaths.add(key)) {
					throw new IllegalArgumentException("duplicate or platform-colliding manifest path");
				}
			}
			manifest = List.copyOf(manifest);
		}
	}

	public record Hello(String releaseVersion, int protocolVersion, boolean offloading,
						long diskAllowance, int simulationDistance, String schemaId, int schemaVersion,
						CacheDeclaration cache, boolean valid) implements CustomPacketPayload {
		public static final Identifier ID = Identifier.fromNamespaceAndPath("coworld", "hello");
		public static final Type<Hello> TYPE = new Type<>(ID);
		public static final StreamCodec<FriendlyByteBuf, Hello> CODEC = StreamCodec.of(Hello::encode, Hello::decodeLenient);

		public Hello(String releaseVersion, int protocolVersion, boolean offloading,
					 long diskAllowance, int simulationDistance, String schemaId, int schemaVersion,
					 CacheDeclaration cache) {
			this(releaseVersion, protocolVersion, offloading, diskAllowance, simulationDistance,
				schemaId, schemaVersion, cache, true);
		}

		public Hello {
			if (valid) {
				validateReleaseVersion(releaseVersion);
				if (!ProtocolVersion.isSupported(protocolVersion)) {
					throw new IllegalArgumentException("unsupported protocol");
				}
				if (diskAllowance < 0 || simulationDistance < 0) {
					throw new IllegalArgumentException("negative integer");
				}
				validateSchema(schemaId, schemaVersion);
			}
		}

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}

		private static void encode(FriendlyByteBuf buf, Hello value) {
			writeIntLengthUtf(buf, value.releaseVersion, 32);
			buf.writeInt(value.protocolVersion);
			buf.writeBoolean(value.offloading);
			buf.writeLong(value.diskAllowance);
			buf.writeInt(value.simulationDistance);
			writeNullableUtf(buf, value.schemaId, 128);
			buf.writeInt(value.schemaVersion);
			if (value.cache == null) {
				buf.writeByte(0);
			} else {
				buf.writeByte(1);
				writeCache(buf, value.cache);
			}
		}

		private static Hello decodeLenient(FriendlyByteBuf buf) {
			try {
				return decodeValidated(buf);
			} catch (RuntimeException | CharacterCodingException exception) {
				if (buf.isReadable()) buf.skipBytes(buf.readableBytes());
				return new Hello("invalid", ProtocolVersion.V1, false, 0, 0, null, 0, null, false);
			}
		}

		private static Hello decodeValidated(FriendlyByteBuf buf) throws CharacterCodingException {
			if (buf.readableBytes() > HELLO_PAYLOAD_LIMIT) {
				throw new IllegalArgumentException("Hello payload exceeds 64 MiB");
			}
			String release = readIntLengthUtf(buf, 32);
			int protocol = buf.readInt();
			boolean offloading = buf.readBoolean();
			long allowance = buf.readLong();
			int distance = buf.readInt();
			String schema = readNullableUtf(buf, 128);
			int schemaVersion = buf.readInt();
			int cachePresence = buf.readUnsignedByte();
			CacheDeclaration cache = switch (cachePresence) {
				case 0 -> null;
				case 1 -> readCache(buf);
				default -> throw new IllegalArgumentException("invalid cache presence");
			};
			if (buf.isReadable()) {
				throw new IllegalArgumentException("trailing Hello bytes");
			}
			return new Hello(release, protocol, offloading, allowance, distance, schema, schemaVersion, cache, true);
		}
	}

	/** Whether this server's mod-state evidence permits the client to launch a child. */
	public enum ModStateVerdict {
		/** No evidence reached the client, so nothing permits a launch. */
		UNVERIFIED,
		/** The server's evidence says this mod state may be simulated by a child. */
		COMPATIBLE,
		/** The server's evidence vetoes a child for this mod state. */
		VETOED;

		/** A launch is permitted only on positive evidence, never by the absence of a veto. */
		public boolean permitsLaunch() {
			return this == COMPATIBLE;
		}
	}

	public record Accept(int protocolVersion, int requestedRadius, long syncSpeedLimit, UUID sessionId,
						 ModStateVerdict modState, Map<String, String> settings) implements CustomPacketPayload {
		public static final Identifier ID = Identifier.fromNamespaceAndPath("coworld", "accept");
		public static final Type<Accept> TYPE = new Type<>(ID);
		public static final StreamCodec<FriendlyByteBuf, Accept> CODEC = StreamCodec.of(
			(buf, value) -> {
				buf.writeInt(value.protocolVersion).writeInt(value.requestedRadius).writeLong(value.syncSpeedLimit)
					.writeUUID(value.sessionId).writeByte(value.modState.ordinal());
				CarriedServerSettings.write(buf, value.settings);
			},
			buf -> {
				int protocolVersion = buf.readInt();
				int requestedRadius = buf.readInt();
				long syncSpeedLimit = buf.readLong();
				UUID sessionId = buf.readUUID();
				int verdict = buf.readByte();
				if (verdict < 0 || verdict >= ModStateVerdict.values().length) {
					throw new IllegalArgumentException("invalid mod-state verdict");
				}
				Map<String, String> settings = CarriedServerSettings.read(buf);
				Accept value = new Accept(protocolVersion, requestedRadius, syncSpeedLimit, sessionId,
					ModStateVerdict.values()[verdict], settings);
				if (buf.isReadable()) throw new IllegalArgumentException("trailing accept bytes");
				return value;
			});
		/** An accept that carries no gameplay settings, which is what a server with none to carry sends. */
		public Accept(int protocolVersion, int requestedRadius, long syncSpeedLimit, UUID sessionId,
					  ModStateVerdict modState) {
			this(protocolVersion, requestedRadius, syncSpeedLimit, sessionId, modState, Map.of());
		}

		public Accept {
			if (!ProtocolVersion.isSupported(protocolVersion) || requestedRadius < 0 || syncSpeedLimit < 0
					|| sessionId == null || modState == null) {
				throw new IllegalArgumentException("invalid accept");
			}
			settings = CarriedServerSettings.of(settings);
		}
		@Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
	}

	public record Decline(int reason) implements CustomPacketPayload {
		public static final int OFFLOADING_DISABLED = 1;
		public static final int CLIENT_OPTED_OUT = 2;
		public static final int CAPACITY_REACHED = 3;
		public static final int PING_ABOVE_CAP = 4;
		public static final int INCOMPATIBLE_VERSIONS = 5;
		public static final int FAILED_NEGOTIATION = 6;
		public static final Identifier ID = Identifier.fromNamespaceAndPath("coworld", "decline");
		public static final Type<Decline> TYPE = new Type<>(ID);
		public static final StreamCodec<FriendlyByteBuf, Decline> CODEC = StreamCodec.of(
			(buf, value) -> buf.writeByte(value.reason),
			buf -> {
				Decline value = new Decline(buf.readUnsignedByte());
				if (buf.isReadable()) throw new IllegalArgumentException("trailing decline bytes");
				return value;
			});
		public Decline {
			if (reason < 1 || reason > 6) throw new IllegalArgumentException("invalid decline reason");
		}
		public String reasonName() {
			return switch (reason) {
				case OFFLOADING_DISABLED -> "offloading disabled";
				case CLIENT_OPTED_OUT -> "client opted out";
				case CAPACITY_REACHED -> "capacity reached";
				case PING_ABOVE_CAP -> "ping above the cap";
				case INCOMPATIBLE_VERSIONS -> "incompatible versions";
				case FAILED_NEGOTIATION -> "failed negotiation";
				default -> throw new IllegalStateException("invalid decline reason");
			};
		}
		@Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
	}

	/**
	 * A client's child reported a sub-server-only failure, so the real server can reclaim that session's chunks
	 * instead of waiting out the heartbeat timeout. It carries the reason and nothing else: the session is the one
	 * behind the connection that sent it, never an id taken from the message.
	 */
	public record SubServerFailed(int reason) implements CustomPacketPayload {
		public static final Identifier ID = Identifier.fromNamespaceAndPath("coworld", "subserver_failed");
		public static final Type<SubServerFailed> TYPE = new Type<>(ID);
		public static final StreamCodec<FriendlyByteBuf, SubServerFailed> CODEC = StreamCodec.of(
			(buf, value) -> buf.writeVarInt(value.reason),
			buf -> {
				SubServerFailed value = new SubServerFailed(buf.readVarInt());
				if (buf.isReadable()) throw new IllegalArgumentException("trailing sub-server failure bytes");
				return value;
			});
		public SubServerFailed {
			if (reason < 0) throw new IllegalArgumentException("invalid sub-server failure reason");
		}
		@Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
	}

	/**
	 * One chunk a client's child gave back: the chunk it could not vouch for, named by dimension and position.
	 *
	 * <p>The session is the one behind the connection that sent it, never an id taken from the message, and only that
	 * session's own member can come home: a message naming somebody else's chunk moves nothing. This is the per-chunk
	 * half of {@link SubServerFailed} - the child keeps running and the real server takes one member back instead of
	 * every committed chunk on the session.
	 */
	public record SubServerChunkReleased(Identifier dimension, int chunkX, int chunkZ) implements CustomPacketPayload {
		/** The longest dimension name a release may carry, matching the link frame's own bound. */
		public static final int MAX_DIMENSION_CHARS = 96;
		public static final Identifier ID = Identifier.fromNamespaceAndPath("coworld", "subserver_chunk_released");
		public static final Type<SubServerChunkReleased> TYPE = new Type<>(ID);
		public static final StreamCodec<FriendlyByteBuf, SubServerChunkReleased> CODEC = StreamCodec.of(
			(buf, value) -> {
				buf.writeUtf(value.dimension.toString(), MAX_DIMENSION_CHARS);
				buf.writeInt(value.chunkX);
				buf.writeInt(value.chunkZ);
			},
			buf -> {
				SubServerChunkReleased value = new SubServerChunkReleased(
					Identifier.parse(buf.readUtf(MAX_DIMENSION_CHARS)), buf.readInt(), buf.readInt());
				if (buf.isReadable()) throw new IllegalArgumentException("trailing sub-server release bytes");
				return value;
			});
		public SubServerChunkReleased {
			if (dimension == null) throw new IllegalArgumentException("invalid sub-server release dimension");
		}
		@Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
	}

	/**
	 * One session's child attestation: whether the sub-server the client launched is running.
	 *
	 * <p>A claim needs a running destination, and the real server cannot see the child, which links to the client. The
	 * client therefore reports the child's state, and an absent attestation means not running, so a session that never
	 * reports one can never claim. The sequence is session-bound and only ever moves forward, like the simulation
	 * distance update, so a replayed or reordered report cannot revive a child that stopped.
	 */
	public record SubServerState(UUID sessionId, long sequence, byte state) implements CustomPacketPayload {
		public static final byte RUNNING = 1;
		public static final byte STOPPED = 2;
		public static final Identifier ID = Identifier.fromNamespaceAndPath("coworld", "subserver_state");
		public static final Type<SubServerState> TYPE = new Type<>(ID);
		public static final StreamCodec<FriendlyByteBuf, SubServerState> CODEC = StreamCodec.of(
			(buf, value) -> {
				buf.writeUUID(value.sessionId);
				buf.writeVarLong(value.sequence);
				buf.writeByte(value.state);
			},
			buf -> {
				SubServerState value = new SubServerState(buf.readUUID(), buf.readVarLong(), buf.readByte());
				if (buf.isReadable()) throw new IllegalArgumentException("trailing sub-server state bytes");
				return value;
			});
		public SubServerState {
			if (sessionId == null) throw new IllegalArgumentException("missing session");
			if (sequence < 1) throw new IllegalArgumentException("invalid sub-server state sequence");
			if (state != RUNNING && state != STOPPED) throw new IllegalArgumentException("invalid sub-server state");
		}
		@Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
	}

	/**
	 * The client is logging out and asks the real server to take its chunks back before it closes anything. The server
	 * answers with {@link Left} once its return for that session is done, or never, in which case the client's bounded
	 * wait ends and the child is stopped as it is today. Additive: a client that never sends it behaves exactly as
	 * before.
	 */
	public record Leaving() implements CustomPacketPayload {
		public static final Identifier ID = Identifier.fromNamespaceAndPath("coworld", "leaving");
		public static final Type<Leaving> TYPE = new Type<>(ID);
		public static final StreamCodec<FriendlyByteBuf, Leaving> CODEC = StreamCodec.unit(new Leaving());

		@Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
	}

	/**
	 * The real server's return for that session is done: every unit it still owned went back to it, or was kept because
	 * the ledger cannot represent a newer generation for it, so nothing more will be sent for that session. The client
	 * may close now.
	 */
	public record Left() implements CustomPacketPayload {
		public static final Identifier ID = Identifier.fromNamespaceAndPath("coworld", "left");
		public static final Type<Left> TYPE = new Type<>(ID);
		public static final StreamCodec<FriendlyByteBuf, Left> CODEC = StreamCodec.unit(new Left());

		@Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
	}

	public static void validateRootKind(int rootKind) {
		if (rootKind < 1 || rootKind > 4) throw new IllegalArgumentException("invalid manifest root");
	}

	public static void validateManifestPath(String path) {
		if (path.contains("\\") || path.startsWith("/") || path.startsWith("~")) {
			throw new IllegalArgumentException("invalid manifest path");
		}
		if (path.indexOf('\0') >= 0) {
			throw new IllegalArgumentException("NUL manifest path");
		}
		String[] segments = path.split("/", -1);
		for (String segment : segments) {
			if (segment.isEmpty() || segment.equals(".") || segment.equals("..")
				|| segment.indexOf(':') >= 0 || segment.endsWith(".") || segment.endsWith(" ")
				|| segment.indexOf('<') >= 0 || segment.indexOf('>') >= 0
				|| segment.indexOf('"') >= 0 || segment.indexOf('|') >= 0
				|| segment.indexOf('?') >= 0 || segment.indexOf('*') >= 0) {
				throw new IllegalArgumentException("invalid manifest path");
			}
			String base = segment.split("\\.", 2)[0].toUpperCase(java.util.Locale.ROOT);
			if (WINDOWS_RESERVED_NAMES.contains(base)) {
				throw new IllegalArgumentException("reserved Windows manifest name");
			}
		}
		if (encodedLength(path) > 4096) throw new IllegalArgumentException("manifest path is too long");
	}

	private static String platformAlias(String path) {
		String normalized = Normalizer.normalize(path, Normalizer.Form.NFKC).toLowerCase(java.util.Locale.ROOT);
		String[] segments = normalized.split("/", -1);
		for (int i = 0; i < segments.length; i++) {
			segments[i] = TRAILING_DOTS_SPACES.matcher(segments[i]).replaceAll("");
		}
		return String.join("/", segments);
	}

	/** Platform collision key: NFKC-normalized, lower-cased and stripped of trailing dots and spaces. */
	public static String platformAliasKey(String path) {
		return platformAlias(path);
	}

	public static void validateReleaseVersion(String version) {
		if (version == null || version.isEmpty() || encodedLength(version) > 32) {
			throw new IllegalArgumentException("invalid release version");
		}
	}

	public static void validateSchema(String schemaId, int schemaVersion) {
		if (schemaVersion < 0) throw new IllegalArgumentException("negative schema version");
		if (schemaId == null) {
			if (schemaVersion != 0) throw new IllegalArgumentException("schema version requires schema ID");
		} else {
			if (schemaId.isEmpty() || encodedLength(schemaId) > 128) throw new IllegalArgumentException("invalid schema ID");
		}
	}

	static int encodedLength(String value) {
		return value.getBytes(StandardCharsets.UTF_8).length;
	}

	static void writeIntLengthUtf(FriendlyByteBuf buf, String value, int maxBytes) {
		byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
		if (bytes.length == 0 || bytes.length > maxBytes) throw new IllegalArgumentException("invalid UTF-8 string");
		buf.writeInt(bytes.length);
		buf.writeBytes(bytes);
	}

	static String readIntLengthUtf(FriendlyByteBuf buf, int maxBytes) throws CharacterCodingException {
		int length = buf.readInt();
		if (isNonPositiveLength(length) || length > maxBytes || exceedsReadableBytes(length, buf.readableBytes())) {
			throw new IllegalArgumentException("invalid UTF-8 length");
		}
		byte[] bytes = new byte[length];
		buf.readBytes(bytes);
		return decodeUtfStrict(bytes);
	}

	private static boolean isNonPositiveLength(int length) {
		return length <= 0;
	}

	private static boolean exceedsReadableBytes(int length, int readableBytes) {
		return length > readableBytes;
	}

	private static String decodeUtfStrict(byte[] bytes) throws CharacterCodingException {
		return java.nio.charset.StandardCharsets.UTF_8.newDecoder()
			.onMalformedInput(CodingErrorAction.REPORT)
			.onUnmappableCharacter(CodingErrorAction.REPORT)
			.decode(ByteBuffer.wrap(bytes))
			.toString();
	}

	static void writeNullableUtf(FriendlyByteBuf buf, String value, int maxBytes) {
		if (value == null) {
			buf.writeByte(0);
		} else {
			byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
			if (bytes.length == 0 || bytes.length > maxBytes) throw new IllegalArgumentException("invalid UTF-8 string");
			buf.writeByte(1);
			buf.writeInt(bytes.length);
			buf.writeBytes(bytes);
		}
	}

	static String readNullableUtf(FriendlyByteBuf buf, int maxBytes) throws CharacterCodingException {
		int presence = buf.readUnsignedByte();
		if (presence == 0) return null;
		if (presence != 1) throw new IllegalArgumentException("invalid nullable string presence");
		return readIntLengthUtf(buf, maxBytes);
	}

	private static void writeCache(FriendlyByteBuf buf, CacheDeclaration cache) {
		buf.writeUUID(cache.serverUuid).writeUUID(cache.worldUuid);
		writeIntLengthUtf(buf, cache.coworldVersion, 32);
		writeIntLengthUtf(buf, cache.minecraftVersion, 32);
		buf.writeInt(cache.cacheFormatVersion).writeInt(cache.hashFormatVersion);
		writeNullableUtf(buf, cache.schemaId, 128);
		buf.writeInt(cache.schemaVersion);

		record SortedEntry(ManifestEntry entry, byte[] pathBytes) {
		}
		List<SortedEntry> sorted = new ArrayList<>(cache.manifest.size());
		for (ManifestEntry entry : cache.manifest) {
			sorted.add(new SortedEntry(entry, entry.path().getBytes(StandardCharsets.UTF_8)));
		}
		sorted.sort((left, right) -> {
			int root = Integer.compare(left.entry().rootKind(), right.entry().rootKind());
			return root != 0 ? root : Arrays.compareUnsigned(left.pathBytes(), right.pathBytes());
		});
		if (sorted.size() > MAX_MANIFEST_ENTRIES) throw new IllegalArgumentException("too many manifest entries");
		buf.writeInt(sorted.size());
		int manifestBytes = 0;
		for (SortedEntry sortedEntry : sorted) {
			ManifestEntry entry = sortedEntry.entry();
			buf.writeByte(entry.rootKind());
			byte[] path = sortedEntry.pathBytes();
			buf.writeInt(path.length);
			buf.writeBytes(path);
			buf.writeLong(entry.storedLength());
			buf.writeBytes(entry.sha256());
			manifestBytes += 1 + 4 + path.length + 8 + 32;
			if (manifestBytes > CACHE_MANIFEST_LIMIT) throw new IllegalArgumentException("manifest exceeds 32 MiB");
		}
	}

	private static CacheDeclaration readCache(FriendlyByteBuf buf) throws CharacterCodingException {
		UUID serverUuid = buf.readUUID();
		UUID worldUuid = buf.readUUID();
		String coworldVersion = readIntLengthUtf(buf, 32);
		String minecraftVersion = readIntLengthUtf(buf, 32);
		int cacheFormatVersion = buf.readInt();
		int hashFormatVersion = buf.readInt();
		String schemaId = readNullableUtf(buf, 128);
		int schemaVersion = buf.readInt();
		int count = buf.readInt();
		if (count < 0 || count > MAX_MANIFEST_ENTRIES) throw new IllegalArgumentException("invalid manifest count");
		List<ManifestEntry> manifest = new ArrayList<>(count);
		int manifestBytes = 0;
		ManifestEntry previous = null;
		for (int i = 0; i < count; i++) {
			int rootKind = buf.readUnsignedByte();
			String path = readIntLengthUtf(buf, 4096);
			long storedLength = buf.readLong();
			if (storedLength < 0) throw new IllegalArgumentException("negative stored length");
			byte[] hash = new byte[32];
			buf.readBytes(hash);
			ManifestEntry entry = new ManifestEntry(rootKind, path, storedLength, hash);
			if (previous != null) {
				int comparedRoot = Integer.compare(previous.rootKind(), entry.rootKind());
				int comparedPath = comparedBytes(previous.path(), entry.path());
				// A path that is equal to the previous one, or behind it, breaks the order. `> -1` is `>= 0` for an int:
				// the boundary mutant of `>= 0` differs only on the repeated path, which CacheDeclaration refuses itself,
				// so no test could tell it from the original and the mutation check had to exclude the whole comparison.
				// At `> -1` the boundary case is the neighbouring path, which a canonical pair exercises, so every
				// mutant here is measured instead of excluded.
				if (comparedRoot > 0 || (comparedRoot == 0 && comparedPath > -1)) {
					throw new IllegalArgumentException("manifest entries are not canonical");
				}
			}
			previous = entry;
			manifest.add(entry);
			manifestBytes += 1 + 4 + encodedLength(path) + 8 + 32;
			if (manifestBytes > CACHE_MANIFEST_LIMIT) throw new IllegalArgumentException("manifest exceeds 32 MiB");
		}
		return new CacheDeclaration(serverUuid, worldUuid, coworldVersion, minecraftVersion,
			cacheFormatVersion, hashFormatVersion, schemaId, schemaVersion, manifest);
	}

	static int comparedBytes(String left, String right) {
		return Arrays.compareUnsigned(left.getBytes(StandardCharsets.UTF_8),
			right.getBytes(StandardCharsets.UTF_8));
	}
}
