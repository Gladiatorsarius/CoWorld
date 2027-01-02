package gladiatorsarius.coworld.server.sync;

import gladiatorsarius.coworld.common.protocol.SnapshotPackets;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import gladiatorsarius.coworld.server.syncorder.BackgroundSyncQueue;
import gladiatorsarius.coworld.common.log.CoWorldLog;
import gladiatorsarius.coworld.logcapture.CapturedLog;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ServerChunkSnapshotChainTest {
	private static final Identifier DIMENSION = Identifier.fromNamespaceAndPath("minecraft", "overworld");
	private static final ChunkPos CENTER = new ChunkPos(0, 0);
	private static final ChunkHashComparer.ChunkKey CHUNK =
		new ChunkHashComparer.ChunkKey(DIMENSION, CENTER);
	private static final UUID SESSION = new UUID(0L, 71L);
	private static final byte[] CANONICAL = {7, 8, 9};

	@Test
	void theChainExposesTheOneVersionBookkeepingItAnchorsTo() {
		var fixture = new Fixture();

		var versions = fixture.chain.versions();

		assertTrue(versions.anchor(CHUNK, 12, 3), "the exposed object accepts an anchor");
		assertEquals(new ServerChunkVersions.Boundary(12, 3), fixture.chain.versions().boundary(CHUNK).orElseThrow(),
			"a second read of the same object sees it, so an installed cycle and a snapshot share one boundary");
	}

	@Test
	void thePlanHandsTheSenderTheUnitsAndTheReaderTheSessionsAnswer() {
		var fixture = new Fixture();
		var unit = java.util.Set.of(CENTER);
		var identity = new UUID(0L, 99L);
		fixture.units = List.of(unit);
		fixture.identities = chunk -> CENTER.equals(chunk) ? List.of(identity) : List.of();

		assertEquals(List.of(unit), fixture.chain.preparingUnits(SESSION, DIMENSION),
			"the plan's units are the sessions' answer, not an empty list: a snapshot's member list comes from here");
		assertEquals(List.of(identity), fixture.chain.identitiesOf(DIMENSION, CENTER),
			"the reader asks the sessions for the chunk it was given");
		// And through the object the sender is actually handed: an empty-return mutant there is invisible to the
		// assertions above, because those call the chain's own methods.
		var handed = fixture.chain.chunks();
		assertEquals(List.of(unit), handed.preparingUnits(SESSION, DIMENSION),
			"the plan the sender is handed answers the sessions' units, not an empty list");
		assertEquals(List.of(identity), handed.identitiesOf(DIMENSION, CENTER),
			"and it answers the sessions' identities for the chunk it was asked about");
	}

	@Test
	void theChainReportsItsCompletedTick() {
		var fixture = new Fixture();

		assertEquals(7L, fixture.chain.completedTick());
	}

	@Test
	void settleAndResendIgnoreAMissingArgument() {
		var fixture = new Fixture();

		assertDoesNotThrow(() -> fixture.chain.settleDeclared(null, DIMENSION, CENTER));
		assertDoesNotThrow(() -> fixture.chain.settleDeclared(SESSION, null, CENTER));
		assertDoesNotThrow(() -> fixture.chain.settleDeclared(SESSION, DIMENSION, null));
		assertDoesNotThrow(() -> fixture.chain.resend(null, DIMENSION, CENTER));
		assertDoesNotThrow(() -> fixture.chain.resend(SESSION, null, CENTER));
		assertDoesNotThrow(() -> fixture.chain.resend(SESSION, DIMENSION, null));
	}

	@Test
	void aCaptureThatThrowsIsRefusedInsteadOfEscapingTheTick() {
		var fixture = new Fixture();
		fixture.captureThrows = true;
		fixture.chain.join(SESSION);

		assertDoesNotThrow(() -> fixture.chain.tick(fixture.sends));

		assertTrue(fixture.sent.isEmpty(), "a capture that threw still sent a snapshot");
		assertTrue(fixture.chain.versions().boundary(CHUNK).isEmpty(),
			"a capture that threw left its anchor behind");
	}

	@Test
	void aSentSnapshotSeedsTheListenerAndADefaultListenerIsSilent() {
		var fixture = new Fixture();
		var seeded = new ArrayList<String>();
		fixture.chain.onSeeded((session, dimension, chunk, completedTick, version) ->
			seeded.add(session + "/" + completedTick + "/" + version));
		fixture.chain.join(SESSION);
		fixture.chain.tick(fixture.sends);

		assertEquals(List.of(SESSION + "/7/0"), seeded, "a sent snapshot did not seed the listener");

		var silent = new Fixture();
		silent.chain.onSeeded(null);
		silent.chain.join(SESSION);
		assertDoesNotThrow(() -> silent.chain.tick(silent.sends));
	}

	@Test
	void settlingAStreamedChunkReusesItsDigest() {
		var fixture = new Fixture();
		fixture.chain.join(SESSION);
		fixture.chain.tick(fixture.sends);
		assertEquals(1, fixture.sent.size());

		fixture.chain.settleDeclared(SESSION, DIMENSION, CENTER);

		assertEquals(List.of(CHUNK), fixture.reused, "settling a streamed chunk did not reuse its digest");
	}

	@Test
	void aCaptureThatThrowsIsLoggedAndDeclined() {
		CoWorldLog.configure("debug");
		try (var capture = CapturedLog.attach("CoWorldServer")) {
			var fixture = new Fixture();
			fixture.captureThrows = true;
			fixture.chain.join(SESSION);
			fixture.chain.tick(fixture.sends);

			assertTrue(capture.lines().stream().anyMatch(line -> line.message().contains("capture threw")),
				capture.lines().toString());
		} finally {
			CoWorldLog.configure("normal");
		}
	}

	/**
	 * The two pass-throughs the server uses for a refusal report: the chain hands the report to its sender, and it hands
	 * over the set of chunks a session's relay carries. Both are one line each in production, which is exactly why they
	 * need a test here - a mutant that drops the call leaves every other test green.
	 */
	@Test
	void aRefusedChunkIsOfferedAgainThroughTheChainAndSpaced() {
		var fixture = new Fixture();
		fixture.preparing = List.of(CENTER);
		fixture.chain.join(SESSION);
		fixture.chain.tick(fixture.sends);
		assertEquals(1, fixture.sent.size());
		fixture.tick = 8L;

		assertTrue(fixture.chain.resendOnRefusal(SESSION, DIMENSION, CENTER),
			"the chain hands the report to the sender, which clears the chunk's delivery record");
		assertFalse(fixture.chain.resendOnRefusal(SESSION, DIMENSION, CENTER),
			"and the sender spaces two reports for one chunk");

		fixture.tick = 9L;
		fixture.chain.tick(fixture.sends);

		assertEquals(2, fixture.sent.size(), "the chunk the destination refused goes again");
	}

	@Test
	void aChunkARelayCarriesIsNotOfferedAgainThroughTheChain() {
		var fixture = new Fixture();
		fixture.preparing = List.of(CENTER);
		fixture.chain.carriedByRelay((session, dimension, chunk) -> true);
		fixture.chain.join(SESSION);
		fixture.chain.tick(fixture.sends);
		assertEquals(1, fixture.sent.size());

		fixture.tick = 8L + ChunkSnapshotSender.RESEND_TICKS;
		fixture.chain.tick(fixture.sends);

		assertEquals(1, fixture.sent.size(),
			"the chain does not re-send a chunk the session's relay carries, however long the window is");
	}

	@Test
	void aResentChunkIsOfferedAgainInsideTheResendWindow() {
		var fixture = new Fixture();
		fixture.preparing = List.of(CENTER);
		fixture.chain.join(SESSION);
		fixture.chain.tick(fixture.sends);
		assertEquals(1, fixture.sent.size());
		fixture.tick = 8L;
		fixture.chain.tick(fixture.sends);
		assertEquals(1, fixture.sent.size(), "the resend window did not suppress a second snapshot");

		fixture.chain.resend(SESSION, DIMENSION, CENTER);
		fixture.tick = 9L;
		fixture.chain.tick(fixture.sends);

		assertEquals(2, fixture.sent.size(), "a resent chunk was not offered again inside the window");
	}

	/** One assembled chain, its fakes and what it sent. */
	private static final class Fixture {
		private final ServerChunkMarks marks = new ServerChunkMarks();
		private final List<SnapshotPackets.Snapshot> sent = new ArrayList<>();
		private final List<ChunkHashComparer.ChunkKey> captured = new ArrayList<>();
		private final List<ChunkHashComparer.ChunkKey> reused = new ArrayList<>();
		private final SessionSnapshots.Sends sends = (session, snapshot) -> sent.add(snapshot);
		private long tick = 7L;
		private boolean ownsTheChunk = true;
		private boolean ownsEveryChunk;
		private long generation;
		private int ownershipRadius;
		private int viewDistance;
		private boolean hasSample = true;
		private Identifier sampleDimension = DIMENSION;
		private double sampleX = 1.0;
		private double sampleZ = 1.0;
		private int ownershipLookups;
		/** How many capture attempts still refuse before the fixture's capture starts producing bytes. */
		private int refusalsLeft;
		private boolean captureThrows;
		private List<ChunkPos> preparing = List.of();
		private List<java.util.Set<ChunkPos>> units = List.of();
		private java.util.function.Function<ChunkPos, List<UUID>> identities = chunk -> List.of();
		private ServerChunkSnapshotChain chain;

		private Fixture() {
			chain = new ServerChunkSnapshotChain(() -> tick,
				(chunk, boundary) -> {
					captured.add(chunk);
					if (captureThrows) throw new IllegalStateException("unreadable");
					if (refusalsLeft > 0) {
						refusalsLeft--;
						return ChunkSnapshotSender.Captures.Captured.declined(false);
					}
					return ChunkSnapshotSender.Captures.Captured.of(CANONICAL.clone());
				},
				new ServerChunkSnapshotChain.Ownership() {
					@Override
					public Optional<UUID> ownerSessionOf(Identifier dimension, ChunkPos position) {
						ownershipLookups++;
						boolean owned = ownsEveryChunk || (ownsTheChunk && CENTER.equals(position));
						return owned && DIMENSION.equals(dimension) ? Optional.of(SESSION) : Optional.empty();
					}

					@Override
					public long generationOf(ChunkHashComparer.ChunkKey chunk) {
						return generation;
					}
				},
				new ServerChunkSnapshotChain.Sessions() {
					@Override
					public int ownershipRadius(UUID session) {
						return ownershipRadius;
					}

					@Override
					public int viewDistance(UUID session) {
						return viewDistance;
					}

					@Override
					public List<ChunkPos> preparing(UUID session, Identifier dimension) {
						return preparing;
					}

					@Override
					public java.util.List<? extends java.util.Collection<ChunkPos>> preparingUnits(UUID session,
							Identifier dimension) {
						return units;
					}

					@Override
					public List<UUID> identitiesOf(Identifier dimension, ChunkPos chunk) {
						return identities.apply(chunk);
					}

					@Override
					public BackgroundSyncQueue.PlayerSample sampleOf(UUID session, long completedTick) {
						return hasSample
							? new BackgroundSyncQueue.PlayerSample(completedTick, sampleDimension, sampleX, sampleZ,
								false) : null;
					}
				}, marks, new ChunkSnapshotSender.Hashes() {
					@Override
					public boolean reuse(UUID session, ChunkHashComparer.ChunkKey chunk, byte[] canonical) {
						return false;
					}

					@Override
					public boolean reuseDigest(UUID session, ChunkHashComparer.ChunkKey chunk, byte[] digest) {
						reused.add(chunk);
						return false;
					}
				});
		}

		private void tick() {
			chain.tick(sends);
		}
	}

	@Test
	void aJoinedSessionReceivesItsChunkSnapshot() {
		var fixture = new Fixture();
		fixture.chain.join(SESSION);

		fixture.tick();

		assertEquals(1, fixture.sent.size());
		var snapshot = fixture.sent.get(0);
		assertEquals(SESSION, snapshot.sessionId());
		assertEquals(DIMENSION, snapshot.dimension());
		assertEquals(CENTER.x(), snapshot.x());
		assertEquals(CENTER.z(), snapshot.z());
		assertArrayEquals(CANONICAL, snapshot.canonical());
	}

	@Test
	void theFirstSnapshotIsAnchoredAtTheTickItIsTakenAt() {
		var fixture = new Fixture();
		fixture.generation = 4L;
		fixture.chain.join(SESSION);

		fixture.tick();

		var snapshot = fixture.sent.get(0);
		assertEquals(7L, snapshot.completedTick());
		assertEquals(0L, snapshot.version());
		assertEquals(4L, snapshot.generation());
	}

	@Test
	void aRefusedCaptureDoesNotLeaveTheTickItWasRefusedAt() {
		var fixture = new Fixture();
		fixture.refusalsLeft = 1;
		fixture.chain.join(SESSION);

		fixture.tick();
		assertEquals(0, fixture.sent.size(), "a capture that produced nothing is not sent");

		fixture.tick = 9L;
		fixture.tick();

		var snapshot = fixture.sent.get(0);
		assertEquals(9L, snapshot.completedTick(),
			"the anchor the refused attempt stated is dropped, so the snapshot names the tick it was taken at");
		assertEquals(0L, snapshot.version(), "and it still starts the chunk's version bookkeeping");
	}

	@Test
	void anUnchangedChunkKeepsItsVersionAndMovesItsTick() {
		var fixture = new Fixture();
		fixture.chain.join(SESSION);
		fixture.tick();
		fixture.tick = 8L;

		fixture.tick();

		assertEquals(2, fixture.sent.size());
		assertEquals(8L, fixture.sent.get(1).completedTick());
		assertEquals(0L, fixture.sent.get(1).version());
	}

	@Test
	void aMarkedChunkAdvancesTheVersionItsNextSnapshotNames() {
		var fixture = new Fixture();
		fixture.chain.join(SESSION);
		fixture.tick();
		fixture.marks.mark(CHUNK, ServerChunkMarks.Family.BLOCK);
		fixture.tick = 8L;

		fixture.tick();

		assertEquals(2, fixture.sent.size());
		assertEquals(8L, fixture.sent.get(1).completedTick());
		assertEquals(1L, fixture.sent.get(1).version());
	}

	@Test
	void anUnownedChunkIsStillSentAsAViewChunk() {
		var fixture = new Fixture();
		fixture.ownsTheChunk = false;
		fixture.chain.join(SESSION);

		fixture.tick();

		assertEquals(1, fixture.sent.size());
		assertEquals(0L, fixture.sent.get(0).generation());
	}

	@Test
	void aSessionWithoutALiveSessionReceivesNothing() {
		var fixture = new Fixture();
		fixture.ownershipRadius = -1;
		fixture.chain.join(SESSION);

		fixture.tick();

		assertTrue(fixture.sent.isEmpty());
		assertTrue(fixture.captured.isEmpty());
	}

	@Test
	void aSessionWithoutASampleIsSkipped() {
		var fixture = new Fixture();
		fixture.hasSample = false;
		fixture.chain.join(SESSION);

		fixture.tick();

		assertTrue(fixture.sent.isEmpty());
		assertTrue(fixture.captured.isEmpty());
	}

	@Test
	void aLeftSessionReceivesNothing() {
		var fixture = new Fixture();
		fixture.chain.join(SESSION);
		fixture.tick();

		fixture.chain.leave(SESSION);
		fixture.tick = 8L;
		fixture.tick();

		assertEquals(1, fixture.sent.size());
	}

	@Test
	void theChunkSetsAreKeptUntilAnInputChanges() {
		var fixture = new Fixture();
		fixture.chain.join(SESSION);
		fixture.tick();
		assertEquals(1, fixture.ownershipLookups);

		fixture.tick();
		fixture.tick = 9L;
		fixture.tick();

		assertEquals(1, fixture.ownershipLookups);
	}

	@Test
	void aMovedPlayerRebuildsTheChunkSets() {
		var fixture = new Fixture();
		fixture.chain.join(SESSION);
		fixture.tick();

		fixture.sampleX = 40.0;
		fixture.tick();

		assertEquals(2, fixture.ownershipLookups);
	}

	@Test
	void aChangedViewDistanceRebuildsTheChunkSets() {
		var fixture = new Fixture();
		fixture.chain.join(SESSION);
		fixture.tick();

		fixture.viewDistance = 1;
		fixture.tick();

		assertTrue(fixture.ownershipLookups > 1, "a new view distance reused the cached sets");
	}

	@Test
	void aChangedOwnershipRadiusRebuildsTheChunkSets() {
		var fixture = new Fixture();
		fixture.chain.join(SESSION);
		fixture.tick();

		fixture.ownershipRadius = 1;
		fixture.tick();

		assertTrue(fixture.ownershipLookups > 1, "a new ownership radius reused the cached sets");
	}

	@Test
	void aChangedDimensionRebuildsTheChunkSets() {
		var fixture = new Fixture();
		fixture.chain.join(SESSION);
		fixture.tick();

		fixture.sampleDimension = Identifier.fromNamespaceAndPath("minecraft", "the_nether");
		fixture.tick();

		assertEquals(2, fixture.ownershipLookups);
	}

	@Test
	void aLeftSessionBuildsItsChunkSetsAgain() {
		var fixture = new Fixture();
		fixture.chain.join(SESSION);
		fixture.tick();

		fixture.chain.leave(SESSION);
		fixture.chain.join(SESSION);
		fixture.tick();

		assertEquals(2, fixture.ownershipLookups);
	}

	@Test
	void aLeftSessionReleasesTheChunksItTracked() {
		var fixture = new Fixture();
		fixture.chain.join(SESSION);
		fixture.tick();
		assertTrue(fixture.marks.watching(CHUNK), "the sent chunk was not tracked");

		fixture.chain.leave(SESSION);

		assertFalse(fixture.marks.watching(CHUNK));
	}

	@Test
	void aLeftSessionStartsItsPlanAgain() {
		var fixture = new Fixture();
		fixture.ownsEveryChunk = true;
		fixture.ownershipRadius = 1;
		fixture.chain.join(SESSION);
		fixture.tick();
		SnapshotPackets.Snapshot first = fixture.sent.get(0);

		fixture.chain.leave(SESSION);
		fixture.chain.join(SESSION);
		fixture.tick = 8L;
		fixture.tick();

		assertEquals(2, fixture.sent.size());
		assertEquals(first.x(), fixture.sent.get(1).x());
		assertEquals(first.z(), fixture.sent.get(1).z());
	}

	@Test
	void stoppingFreesTheNextTicksCapture() {
		var fixture = new Fixture();
		fixture.chain.join(SESSION);
		fixture.tick();

		fixture.chain.stop();
		fixture.chain.join(SESSION);
		fixture.tick();

		assertEquals(2, fixture.sent.size());
	}

	@Test
	void leavingWithoutASessionChangesNothing() {
		var fixture = new Fixture();
		fixture.chain.join(SESSION);
		fixture.tick();
		assertEquals(1, fixture.sent.size(), "the joined session was not sent the first snapshot");

		assertDoesNotThrow(() -> fixture.chain.leave(null));
		assertDoesNotThrow(() -> fixture.chain.leave(new UUID(0L, 72L)));
		fixture.tick = 8L;
		fixture.tick();

		assertEquals(2, fixture.sent.size(), "a leave that names no joined session dropped the one that is joined");
	}

	@Test
	void stoppingStopsTheSnapshots() {
		var fixture = new Fixture();
		fixture.chain.join(SESSION);
		fixture.tick();

		fixture.chain.stop();
		fixture.tick = 8L;
		fixture.tick();

		assertEquals(1, fixture.sent.size());
	}

	@Test
	void refusesToWorkWithoutItsInputs() {
		var fixture = new Fixture();
		assertThrows(NullPointerException.class, () -> fixture.chain.tick(null));
		assertThrows(NullPointerException.class, () -> new ServerChunkSnapshotChain(() -> 0L,
			(chunk, boundary) -> ChunkSnapshotSender.Captures.Captured.declined(false), ServerChunkSnapshotChain.NO_OWNERSHIP,
			new ServerChunkSnapshotChain.Sessions() {
				@Override
				public int ownershipRadius(UUID session) {
					return 0;
				}

				@Override
				public int viewDistance(UUID session) {
					return 0;
				}

				@Override
				public BackgroundSyncQueue.PlayerSample sampleOf(UUID session, long completedTick) {
					return null;
				}
			}, null));
		assertThrows(NullPointerException.class, () -> fixture.chain.join(null));
		assertThrows(NullPointerException.class, () -> new ServerChunkSnapshotChain(null,
			(chunk, boundary) -> ChunkSnapshotSender.Captures.Captured.declined(false), ServerChunkSnapshotChain.NO_OWNERSHIP,
			new ServerChunkSnapshotChain.Sessions() {
				@Override
				public int ownershipRadius(UUID session) {
					return 0;
				}

				@Override
				public int viewDistance(UUID session) {
					return 0;
				}

				@Override
				public BackgroundSyncQueue.PlayerSample sampleOf(UUID session, long completedTick) {
					return null;
				}
			}, new ServerChunkMarks()));
	}

	/**
	 * The chain plans nothing for a session whose last snapshot is still leaving: the parts path keeps one set per
	 * session, so a second snapshot would replace the unfinished one and the receiver would refuse its parts.
	 */
	@Test
	void aSessionStillSendingItsSnapshotIsNotGivenTheNextOne() {
		var fixture = new Fixture();
		fixture.ownsEveryChunk = true;
		fixture.viewDistance = 4;
		fixture.chain.join(SESSION);
		var stillSending = new boolean[]{true};
		SessionSnapshots.Sends sends = new SessionSnapshots.Sends() {
			@Override
			public boolean ready(UUID session) {
				return !stillSending[0];
			}

			@Override
			public void send(UUID session, SnapshotPackets.Snapshot snapshot) {
				fixture.sent.add(snapshot);
			}
		};

		fixture.chain.tick(sends);

		assertTrue(fixture.sent.isEmpty(), "the parts of the last snapshot are still going out");
		assertTrue(fixture.captured.isEmpty(), "nothing is captured for a session that cannot take it yet");

		stillSending[0] = false;
		fixture.chain.tick(sends);

		assertEquals(1, fixture.sent.size());
	}

	@Test
	void noOwnershipLeavesEveryChunkToTheRealServer() {
		assertFalse(ServerChunkSnapshotChain.NO_OWNERSHIP.ownerSessionOf(DIMENSION, CENTER).isPresent());
		assertEquals(0L, ServerChunkSnapshotChain.NO_OWNERSHIP.generationOf(CHUNK));
		assertThrows(NullPointerException.class,
			() -> ServerChunkSnapshotChain.NO_OWNERSHIP.ownerSessionOf(null, CENTER));
		assertThrows(NullPointerException.class,
			() -> ServerChunkSnapshotChain.NO_OWNERSHIP.ownerSessionOf(DIMENSION, null));
		assertThrows(NullPointerException.class, () -> ServerChunkSnapshotChain.NO_OWNERSHIP.generationOf(null));
	}
}
