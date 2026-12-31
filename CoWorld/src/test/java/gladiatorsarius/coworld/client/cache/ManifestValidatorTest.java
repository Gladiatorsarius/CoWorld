package gladiatorsarius.coworld.client.cache;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.MappedByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.ReadableByteChannel;
import java.nio.channels.WritableByteChannel;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import gladiatorsarius.coworld.client.cache.ManifestValidator.Reason;
import gladiatorsarius.coworld.common.protocol.CoWorldPackets.ManifestEntry;
import gladiatorsarius.coworld.common.protocol.SyncPackets.RuntimeArtifact;
import gladiatorsarius.coworld.common.sync.CachePublisher;
import gladiatorsarius.coworld.common.sync.SyncAllowance;
import gladiatorsarius.coworld.common.sync.SyncIdentity;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

final class ManifestValidatorTest {
	private static final SyncIdentity IDENTITY = new SyncIdentity(
		UUID.fromString("00000000-0000-4000-8000-000000000061"),
		UUID.fromString("00000000-0000-4000-8000-000000000062"));
	private static final byte[] HASH = new byte[32];

	@TempDir Path temp;
	private Path root;
	private Path world;
	private SyncAllowance allowance;

	@BeforeEach
	void setUp() throws IOException {
		root = Files.createDirectory(temp.toRealPath().resolve("cache"));
		world = Files.createDirectories(root.resolve(IDENTITY.serverId().toString())
			.resolve(IDENTITY.worldId().toString()));
		allowance = new SyncAllowance(1 << 20);
	}

	@Test
	void findsTheRecordItWroteForTheAddress() throws Exception {
		CacheMetadata metadata = record(IDENTITY, "example.org", 5);

		assertEquals(metadata, ManifestValidator.find(root, "EXAMPLE.org:25565").orElseThrow());
	}

	@Test
	void findsNothingForAnotherAddress() throws Exception {
		record(IDENTITY, "example.org", 5);

		assertTrue(ManifestValidator.find(root, "other.example").isEmpty());
	}

	@Test
	void findsNothingWhenTwoWorldsClaimTheAddress() throws Exception {
		record(IDENTITY, "example.org", 5);
		SyncIdentity second = new SyncIdentity(UUID.randomUUID(), UUID.randomUUID());
		Path other = Files.createDirectories(root.resolve(second.serverId().toString())
			.resolve(second.worldId().toString()));
		writeRevision(other, second, 5);
		ManifestValidator.record(other, metadata(second, "example.org", 5), allowance);

		assertTrue(ManifestValidator.find(root, "example.org").isEmpty());
	}

	@Test
	void findsNothingForACorruptRecord() throws Exception {
		record(IDENTITY, "example.org", 5);
		Files.write(world.resolve(ManifestValidator.FILE), new byte[] {1, 2, 3});

		assertTrue(ManifestValidator.find(root, "example.org").isEmpty());
		assertTrue(ManifestValidator.read(world).isEmpty());
		assertTrue(ManifestValidator.readHeader(world).isEmpty());
	}

	@Test
	void validatesTheRevisionItDescribes() throws Exception {
		CacheMetadata metadata = record(IDENTITY, "example.org", 5);

		assertEquals(new ManifestValidator.Verdict(Reason.INTACT),
			ManifestValidator.validate(world, metadata));
	}

	@Test
	void refusesARevisionWithAMissingFile() throws Exception {
		CacheMetadata metadata = record(IDENTITY, "example.org", 5);
		Files.delete(revision(world, metadata).resolve("mods").resolve("a.jar"));

		assertEquals(new ManifestValidator.Verdict(Reason.MISSING_FILE),
			ManifestValidator.validate(world, metadata));
	}

	@Test
	void refusesARevisionWithAChangedLength() throws Exception {
		CacheMetadata metadata = record(IDENTITY, "example.org", 5);
		Files.write(revision(world, metadata).resolve("mods").resolve("a.jar"), new byte[9]);

		assertEquals(new ManifestValidator.Verdict(Reason.WRONG_LENGTH),
			ManifestValidator.validate(world, metadata));
	}

	@Test
	void refusesARevisionWithAMissingArtifact() throws Exception {
		CacheMetadata metadata = record(IDENTITY, "example.org", 5);
		Files.delete(revision(world, metadata).resolve(CachePublisher.RUNTIME).resolve("server.jar"));

		assertEquals(new ManifestValidator.Verdict(Reason.MISSING_FILE),
			ManifestValidator.validate(world, metadata));
	}

	@Test
	void refusesARecordThatDescribesAnotherDirectory() throws Exception {
		CacheMetadata metadata = record(IDENTITY, "example.org", 5);

		assertEquals(new ManifestValidator.Verdict(Reason.OTHER_DIRECTORY),
			ManifestValidator.validate(temp, metadata));
	}

	@Test
	void replacesAnExistingRecordAndChargesTheLedgerOnce() throws Exception {
		record(IDENTITY, "example.org", 5);
		long firstBytes = allowance.committed();
		record(IDENTITY, "example.org", 6);

		// A replacement is charged for the new file and credited for the old one, not both at once.
		assertEquals(Files.size(world.resolve(ManifestValidator.FILE)), allowance.committed());
		assertEquals(firstBytes, allowance.committed());
		assertEquals(0, allowance.reserved());
	}

	private CacheMetadata record(SyncIdentity identity, String address, int bytes) throws Exception {
		writeRevision(world, identity, bytes);
		CacheMetadata metadata = metadata(identity, address, bytes);
		ManifestValidator.record(world, metadata, allowance);
		return metadata;
	}

	private void writeRevision(Path directory, SyncIdentity identity, int bytes) throws IOException {
		CacheMetadata metadata = metadata(identity, "example.org", bytes);
		Path revision = revision(directory, metadata);
		Files.createDirectories(revision.resolve("mods"));
		Files.createDirectories(revision.resolve(CachePublisher.RUNTIME));
		Files.write(revision.resolve("mods").resolve("a.jar"), new byte[bytes]);
		Files.write(revision.resolve(CachePublisher.RUNTIME).resolve("server.jar"), new byte[7]);
	}

	private static Path revision(Path directory, CacheMetadata metadata) {
		return directory.resolve(CachePublisher.REVISIONS)
			.resolve(java.util.HexFormat.of().formatHex(metadata.revisionId()));
	}

	private static CacheMetadata metadata(SyncIdentity identity, String address, int bytes) {
		return new CacheMetadata(address, identity, "0.106.0-alpha", "26.3", 1, 1, "coworld-v1", 1, HASH,
			new RuntimeArtifact("server.jar", 7, HASH),
			List.of(new ManifestEntry(1, "a.jar", bytes, HASH)));
	}

	@Test
	void theRecordIsFlushedToDiskBeforeItIsMovedIntoPlace() throws Exception {
		// The flush has no other observable effect, so the channel is supplied here and records the request: without it a
		// dropped force call would be invisible.
		var forces = new ArrayList<Boolean>();
		CacheMetadata metadata = metadata(IDENTITY, "example.org", 5);

		ManifestValidator.record(world, metadata, allowance,
			path -> new RecordingChannel(FileChannel.open(path, StandardOpenOption.CREATE,
				StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING,
				LinkOption.NOFOLLOW_LINKS), forces));

		assertEquals(List.of(true), forces);
		assertEquals(metadata, ManifestValidator.read(world).orElseThrow());
	}

	/** A channel that passes everything through and records the durability requests. */
	private static final class RecordingChannel extends FileChannel {
		private final FileChannel delegate;
		private final List<Boolean> forces;

		RecordingChannel(FileChannel delegate, List<Boolean> forces) {
			this.delegate = delegate;
			this.forces = forces;
		}

		@Override public int read(ByteBuffer destination) throws IOException { return delegate.read(destination); }
		@Override public long read(ByteBuffer[] destinations, int offset, int length) throws IOException { return delegate.read(destinations, offset, length); }
		@Override public int read(ByteBuffer destination, long position) throws IOException { return delegate.read(destination, position); }
		@Override public int write(ByteBuffer source) throws IOException { return delegate.write(source); }
		@Override public long write(ByteBuffer[] sources, int offset, int length) throws IOException { return delegate.write(sources, offset, length); }
		@Override public int write(ByteBuffer source, long position) throws IOException { return delegate.write(source, position); }
		@Override public long position() throws IOException { return delegate.position(); }
		@Override public FileChannel position(long newPosition) throws IOException { delegate.position(newPosition); return this; }
		@Override public long size() throws IOException { return delegate.size(); }
		@Override public FileChannel truncate(long size) throws IOException { delegate.truncate(size); return this; }
		@Override public void force(boolean metadata) throws IOException { forces.add(metadata); delegate.force(metadata); }
		@Override public long transferTo(long position, long count, WritableByteChannel target) throws IOException { return delegate.transferTo(position, count, target); }
		@Override public long transferFrom(ReadableByteChannel source, long position, long count) throws IOException { return delegate.transferFrom(source, position, count); }
		@Override public MappedByteBuffer map(MapMode mode, long position, long size) throws IOException { return delegate.map(mode, position, size); }
		@Override public FileLock lock(long position, long size, boolean shared) throws IOException { return delegate.lock(position, size, shared); }
		@Override public FileLock tryLock(long position, long size, boolean shared) throws IOException { return delegate.tryLock(position, size, shared); }
		@Override protected void implCloseChannel() throws IOException { delegate.close(); }
	}

	@Test
	void aDirectoryThatIsNotACanonicalUuidIsNotAWorld() throws Exception {
		// A directory whose name is not a canonical UUID is not a world, so a record inside it cannot claim the
		// address and make the real world ambiguous.
		CacheMetadata metadata = record(IDENTITY, "example.org", 5);
		Path stray = Files.createDirectories(root.resolve("not-a-server").resolve("not-a-world"));
		ManifestValidator.record(stray, metadata, allowance);

		assertEquals(metadata, ManifestValidator.find(root, "example.org").orElseThrow());
	}

	@Test
	void refusesACachePathThatGoesThroughASymbolicLink() throws Exception {
		// The publisher refuses a cache path with a symlink above it, and validation reports that as an unreadable
		// directory rather than throwing at the caller.
		CacheMetadata metadata = record(IDENTITY, "example.org", 5);
		Path link = Files.createSymbolicLink(temp.toRealPath().resolve("linked-cache"), root);

		assertEquals(new ManifestValidator.Verdict(Reason.UNREADABLE),
			ManifestValidator.validate(link.resolve(IDENTITY.serverId().toString())
				.resolve(IDENTITY.worldId().toString()), metadata));
	}

	@Test
	void refusesARevisionDirectoryThatIsGone() throws Exception {
		CacheMetadata metadata = record(IDENTITY, "example.org", 5);
		deleteTree(revision(world, metadata));

		assertEquals(new ManifestValidator.Verdict(Reason.MISSING_FILE),
			ManifestValidator.validate(world, metadata));
	}

	@Test
	void refusesAPathThatIsADirectoryWhereAFileBelongs() throws Exception {
		CacheMetadata metadata = record(IDENTITY, "example.org", 5);
		Path file = revision(world, metadata).resolve("mods").resolve("a.jar");
		Files.delete(file);
		Files.createDirectory(file);

		assertEquals(new ManifestValidator.Verdict(Reason.MISSING_FILE),
			ManifestValidator.validate(world, metadata));
	}

	private static void deleteTree(Path path) throws IOException {
		try (var walk = Files.walk(path)) {
			for (Path each : walk.sorted(java.util.Comparator.reverseOrder()).toList()) {
				Files.delete(each);
			}
		}
	}
}
