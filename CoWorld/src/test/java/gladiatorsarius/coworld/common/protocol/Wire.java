package gladiatorsarius.coworld.common.protocol;

import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static gladiatorsarius.coworld.common.protocol.CoWorldPackets.ManifestEntry;

final class Wire {
	static final UUID SERVER_UUID = new UUID(0L, 1L);
	static final UUID WORLD_UUID = new UUID(0L, 2L);
	static final byte[] HASH = new byte[32];

	private Wire() {
	}

	static FriendlyByteBuf buffer() {
		return new FriendlyByteBuf(Unpooled.buffer());
	}

	static void utf(FriendlyByteBuf buf, String value) {
		byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
		buf.writeInt(bytes.length);
		buf.writeBytes(bytes);
	}

	static void nullableUtf(FriendlyByteBuf buf, String value) {
		if (value == null) {
			buf.writeByte(0);
		} else {
			buf.writeByte(1);
			utf(buf, value);
		}
	}

	static void helloTail(FriendlyByteBuf buf, int protocol, boolean offloading, long allowance,
						  int distance, String schemaId, int schemaVersion, int cachePresence) {
		buf.writeInt(protocol);
		buf.writeBoolean(offloading);
		buf.writeLong(allowance);
		buf.writeInt(distance);
		nullableUtf(buf, schemaId);
		buf.writeInt(schemaVersion);
		buf.writeByte(cachePresence);
	}

	static void cacheHeader(FriendlyByteBuf buf, String coworldVersion, String minecraftVersion,
							int cacheFormatVersion, int hashFormatVersion, String schemaId, int schemaVersion) {
		buf.writeUUID(SERVER_UUID).writeUUID(WORLD_UUID);
		utf(buf, coworldVersion);
		utf(buf, minecraftVersion);
		buf.writeInt(cacheFormatVersion).writeInt(hashFormatVersion);
		nullableUtf(buf, schemaId);
		buf.writeInt(schemaVersion);
	}

	static void entry(FriendlyByteBuf buf, int rootKind, String path, long storedLength) {
		buf.writeByte(rootKind);
		utf(buf, path);
		buf.writeLong(storedLength);
		buf.writeBytes(HASH);
	}

	static CoWorldPackets.CacheDeclaration cache(List<ManifestEntry> manifest) {
		return new CoWorldPackets.CacheDeclaration(SERVER_UUID, WORLD_UUID, "2.1.0", "26.3",
			1, 1, "coworld-v1", 1, manifest);
	}

	static List<ManifestEntry> entries(int count, int pathLength) {
		return entries(count, pathLength, 0);
	}

	static List<ManifestEntry> entries(int count) {
		return entries(count, 8);
	}

	static List<ManifestEntry> entries(int count, int pathLength, int extraOnFirst) {
		List<ManifestEntry> result = new ArrayList<>(count);
		for (int i = 0; i < count; i++) {
			String prefix = String.valueOf(i);
			String path = "0".repeat(6 - prefix.length()) + prefix + "/"
				+ "x".repeat(pathLength - 7 + (i == 0 ? extraOnFirst : 0));
			result.add(new ManifestEntry(1, path, 0, HASH));
		}
		return result;
	}

	static FriendlyByteBuf helloWithCacheHeader() {
		FriendlyByteBuf buf = buffer();
		utf(buf, "2.1.0");
		helloTail(buf, 1, false, 0, 0, null, 0, 1);
		cacheHeader(buf, "2.1.0", "26.3", 1, 1, null, 0);
		return buf;
	}

	static FriendlyByteBuf helloWithEntries(List<ManifestEntry> entries) {
		FriendlyByteBuf buf = helloWithCacheHeader();
		buf.writeInt(entries.size());
		for (ManifestEntry entry : entries) {
			entry(buf, entry.rootKind(), entry.path(), entry.storedLength());
		}
		return buf;
	}

	static CoWorldPackets.Hello decode(FriendlyByteBuf buf) {
		return CoWorldPackets.Hello.CODEC.decode(buf);
	}
}
