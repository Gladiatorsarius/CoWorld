package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.common.config.CoWorldDefaults;
import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.arbitration.ClaimArbiter;
import gladiatorsarius.coworld.server.arbitration.ClaimArbiter.Claimant;
import gladiatorsarius.coworld.server.arbitration.ClaimArbiter.Position;
import gladiatorsarius.coworld.server.handover.HandBackEligibility;
import gladiatorsarius.coworld.server.ownership.ClaimEligibility;
import gladiatorsarius.coworld.server.ownership.ClaimRounds;
import gladiatorsarius.coworld.server.ownership.ClaimRounds.Facts;
import gladiatorsarius.coworld.server.ownership.ClaimRounds.Seed;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.RealServer;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.SubServer;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Boundary;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Chunk;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Status;
import gladiatorsarius.coworld.server.redstone.BorderTopology;
import gladiatorsarius.coworld.server.redstone.VanillaRuleRegistry;
import gladiatorsarius.coworld.server.redstone.capture.BorderBandCaptureDriver;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

/**
 * In-game checks of the claim round against a live server: the real band capture fills the topology from
 * blocks placed in a loaded level, and the round is then sampled and reserved against that topology. A unit
 * test cannot reach either the capture path or a loaded chunk.
 */
public final class ClaimRoundGameTest {
	/**
	 * The resident capture always reads the level's whole column, so the band is the whole column. A vanilla rule
	 * refuses a band holding a state it cannot interpret - a bee nest or a sculk sensor in a seam column is
	 * enough - so the fixture tries a few locations and keeps the first whose band the rules accept. The dust
	 * line itself sits in open air, well above the terrain.
	 */
	private static final int MIN_Y = -64;
	private static final int HEIGHT = 384;
	private static final int DUST_Y = 200;
	/** A refused capture drops its boundary until something marks it again, so the fixture retries a few times. */
	private static final int CAPTURE_ATTEMPTS = 4;
	/** How many locations the fixture tries before it gives up on finding a band the rules accept. */
	private static final int LOCATIONS = 5;

	@GameTest
	public void dustAcrossABorderResolvesTheComponent(GameTestHelper helper) {
		var fixture = fixture(helper);
		helper.assertTrue(fixture.topology().status(fixture.dimension(), fixture.boundary()) == Status.RESOLVED,
			"a dust line across the border must resolve the boundary, got "
				+ fixture.topology().status(fixture.dimension(), fixture.boundary()));
		var component = fixture.topology().graph(fixture.dimension()).component(fixture.west());
		helper.assertTrue(component.status() == Status.RESOLVED,
			"the component that holds the border must be resolved, got " + component.status());
		helper.assertTrue(component.chunks().contains(fixture.east()),
			"the component must carry both sides of the border, got " + component.chunks());
		helper.succeed();
	}

	@GameTest
	public void claimRoundReservesWithoutChangingTheCommittedOwner(GameTestHelper helper) {
		var fixture = fixture(helper);
		// A whole component, so the cap has to be the server's own: a set that grows past a small cap ranks
		// nothing, which is a property of the arbiter, not of the claim path this test is about.
		var ledger = new OwnershipLedger(10);
		var rounds = new ClaimRounds(ledger, new ClaimArbiter(CoWorldDefaults.REDSTONE_TAKEOVER_MAX_CHUNKS, 12),
			fixture.topology());
		var component = fixture.topology().graph(fixture.dimension()).component(fixture.west());
		var centre = centre(component.chunks());
		var session = UUID.randomUUID();
		var position = new Position(fixture.dimensionId(), centre.x() * 16 + 8, centre.z() * 16 + 8);
		var claimant = new Claimant(session, UUID.randomUUID(), position, 8, true, true);
		var seed = new Seed(fixture.dimensionId(), new ChunkPos(fixture.west().x(), fixture.west().z()));

		var won = List.<ClaimRounds.Won>of();
		var offers = java.util.Optional.<List<ClaimRounds.Won>>empty();
		for (int attempt = 0; attempt < 3 && won.isEmpty(); attempt++) {
			offers = rounds.round(helper.getLevel().getServer().getTickCount() + attempt, true, List.of(seed),
				new FixedFacts(claimant, position));
			won = offers.orElse(List.of());
		}

		helper.assertTrue(offers.isPresent(),
			"a round over a resolved component must be ranked, not refused; component=" + component
				+ " revisions=" + fixture.topology().revision(fixture.dimension(), fixture.west())
				+ "/" + fixture.topology().revision(fixture.dimension(), fixture.east()));
		helper.assertTrue(won.size() == 1, "the caught-up claimant must win one offer, got " + won.size()
			+ " for a component of " + component.chunks().size() + " chunks");
		var unit = won.getFirst().offer().unit();
		// The unit is the whole component, which can reach past the two chunks the border joins.
		helper.assertTrue(unit.chunks().contains(new ChunkPos(fixture.west().x(), fixture.west().z()))
				&& unit.chunks().contains(new ChunkPos(fixture.east().x(), fixture.east().z())),
			"the unit must carry both sides of the border, got " + unit.chunks());
		helper.assertTrue(ledger.ownership(fixture.dimensionId(),
				new ChunkPos(fixture.west().x(), fixture.west().z())).owner() == RealServer.INSTANCE,
			"reserving must leave the committed owner in place");
		helper.succeed();
	}

	/**
	 * {@code docs/player-border-handover.md}: "Their occupied chunk blocks routine chunk handovers in either
	 * direction." The stop recheck of a won claim refuses the offer while an unmodded player stands in a member, and
	 * the same offer is eligible when nobody does.
	 */
	@GameTest
	public void anOccupiedMemberRefusesTheWonClaimAtTheStopRecheck(GameTestHelper helper) {
		var fixture = fixture(helper);
		var ledger = new OwnershipLedger(10);
		var arbiter = new ClaimArbiter(CoWorldDefaults.REDSTONE_TAKEOVER_MAX_CHUNKS, 12);
		var rounds = new ClaimRounds(ledger, arbiter, fixture.topology());
		var component = fixture.topology().graph(fixture.dimension()).component(fixture.west());
		var centre = centre(component.chunks());
		var claimant = new Claimant(UUID.randomUUID(), UUID.randomUUID(),
			new Position(fixture.dimensionId(), centre.x() * 16 + 8, centre.z() * 16 + 8), 8, true, true);
		var seed = new Seed(fixture.dimensionId(), new ChunkPos(fixture.west().x(), fixture.west().z()));
		var facts = new AtomicReference<Facts>(new StopFacts(claimant, claimant.position(), false));
		var eligibility = new ClaimEligibility(fixture.topology(), ledger, arbiter, facts::get);

		var won = List.<ClaimRounds.Won>of();
		var offers = java.util.Optional.<List<ClaimRounds.Won>>empty();
		for (int attempt = 0; attempt < 3 && won.isEmpty(); attempt++) {
			offers = rounds.round(helper.getLevel().getServer().getTickCount() + attempt, true, List.of(seed),
				facts.get());
			won = offers.orElse(List.of());
		}
		eligibility.remember(won);
		facts.set(new StopFacts(claimant, claimant.position(), true));

		helper.assertFalse(eligibility.stillEligible(won.getFirst().offer()),
			"an unmodded player standing in a member must refuse the won handover");
		facts.set(new StopFacts(claimant, claimant.position(), false));
		helper.assertTrue(eligibility.stillEligible(won.getFirst().offer()),
			"the same won handover with nobody standing in it stays eligible");
		helper.succeed();
	}

	/**
	 * The same rule on the hand-back path: a routine hand-back of a unit whose member an unmodded player occupies is
	 * refused until the old owner's player has moved strictly farther than the configured 12 chunks from that member,
	 * and a clean owner shutdown may move it anyway.
	 */
	@GameTest
	public void anOccupiedMemberBlocksARoutineHandBackUntilTheOldOwnerIsFarEnough(GameTestHelper helper) {
		var fixture = fixture(helper);
		var ledger = new OwnershipLedger(10);
		var component = fixture.topology().graph(fixture.dimension()).component(fixture.west());
		var chunks = new HashSet<ChunkPos>();
		for (var chunk : component.chunks()) chunks.add(new ChunkPos(chunk.x(), chunk.z()));
		var oldOwner = new SubServer(UUID.randomUUID());
		var occupied = new ChunkPos(fixture.west().x(), fixture.west().z());
		var ownerChunk = new AtomicReference<>(occupied);
		var facts = new OccupantFacts(occupied, ownerChunk::get);
		var releaseDistance = CoWorldDefaults.VANILLA_PLAYER_HANDOVER_RELEASE_DISTANCE;
		commitTo(ledger, fixture.dimensionId(), chunks, oldOwner, 10);
		var offer = ledger.offer(new TransferUnit(fixture.dimensionId(), chunks), oldOwner, RealServer.INSTANCE, 11)
			.orElseThrow(() -> helper.assertionException("the ledger refused the hand-back offer"));
		var routine = new HandBackEligibility(ledger, facts, HandBackEligibility.Reason.ROUTINE, releaseDistance);
		var shutdown = new HandBackEligibility(ledger, facts, HandBackEligibility.Reason.CLEAN_SHUTDOWN,
			releaseDistance);

		helper.assertFalse(routine.stillEligible(offer),
			"an unmodded player standing in a member must refuse a routine hand-back");
		ownerChunk.set(new ChunkPos(occupied.x() + 12, occupied.z()));
		helper.assertFalse(routine.stillEligible(offer),
			"an old owner exactly 12 chunks away stays protected");
		ownerChunk.set(new ChunkPos(occupied.x() + 13, occupied.z()));
		helper.assertTrue(routine.stillEligible(offer), "13 chunks away releases the occupied member");
		helper.assertTrue(shutdown.stillEligible(offer), "a clean owner shutdown may move an occupied member");
		helper.succeed();
	}

	/** The middle of a unit's chunks, so a claimant stands well inside whatever the component turned out to be. */
	private static ChunkPos centre(java.util.Set<Chunk> chunks) {
		int minX = Integer.MAX_VALUE;
		int maxX = Integer.MIN_VALUE;
		int minZ = Integer.MAX_VALUE;
		int maxZ = Integer.MIN_VALUE;
		for (var chunk : chunks) {
			minX = Math.min(minX, chunk.x());
			maxX = Math.max(maxX, chunk.x());
			minZ = Math.min(minZ, chunk.z());
			maxZ = Math.max(maxZ, chunk.z());
		}
		return new ChunkPos((minX + maxX) / 2, (minZ + maxZ) / 2);
	}

	/** A tracked neighbourhood with a dust line across one border, captured through the live capture path. */
	private static Fixture fixture(GameTestHelper helper) {
		Status last = null;
		for (int location = 0; location < LOCATIONS; location++) {
			var fixture = attempt(helper, 200 + location * 96);
			last = fixture.topology().status(fixture.dimension(), fixture.boundary());
			if (last == Status.RESOLVED
					&& fixture.topology().graph(fixture.dimension()).component(fixture.west()).status() == Status.RESOLVED) {
				return fixture;
			}
		}
		throw helper.assertionException("no location gave a band the rules accept, last boundary status " + last);
	}

	private static Fixture attempt(GameTestHelper helper, int offset) {
		MinecraftServer server = helper.getLevel().getServer();
		// The production gate hashes the run directory's mods root, which a game-test run does not have, so the
		// test binds the same vanilla rule set to a fixed identity instead of going through it.
		var rules = VanillaRuleRegistry.vanilla();
		var registry = rules.registry("26.3", "gametest");
		var topology = new BorderTopology(registry);
		var driver = new BorderBandCaptureDriver(topology, rules);
		String dimension = helper.getLevel().dimension().identifier().toString();
		// Away from the structure itself: the framework's own blocks in a band are unknown states to the
		// vanilla rules, and an unknown cell legitimately refuses the boundary.
		var origin = helper.absolutePos(new BlockPos(offset, DUST_Y, offset));
		var west = new Chunk(origin.getX() >> 4, origin.getZ() >> 4);
		var east = new Chunk(west.x() + 1, west.z());
		var boundary = new Boundary(west, east);

		// Every side of every member must be known before the component can resolve, so track the ring too.
		for (int x = west.x() - 2; x <= east.x() + 2; x++) {
			for (int z = west.z() - 2; z <= west.z() + 2; z++) {
				// A band can only be captured from a resident chunk, so load the whole ring first.
				helper.getLevel().getChunk(x, z);
				driver.observe(dimension, MIN_Y, HEIGHT, new Chunk(x, z));
			}
		}
		// A dust line straddling the border along the fixture's own row, each cell supported by stone.
		int borderX = east.x() * 16;
		for (int dx = -2; dx <= 1; dx++) {
			var pos = new BlockPos(borderX + dx, DUST_Y, origin.getZ());
			helper.getLevel().setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
			helper.getLevel().setBlockAndUpdate(pos, Blocks.REDSTONE_WIRE.defaultBlockState());
		}
		for (int x = west.x() - 2; x <= east.x() + 2; x++) {
			for (int z = west.z() - 2; z <= west.z() + 2; z++) {
				driver.markDirty(dimension, new Chunk(x, z));
			}
		}
		// A capture can be refused on a chunk the level has not finished preparing, and a refused boundary is
		// dropped until something marks it dirty again, so capture, retry and only then judge.
		for (int attempt = 0; attempt < CAPTURE_ATTEMPTS; attempt++) {
			for (int x = west.x() - 2; x <= east.x() + 2; x++) {
				for (int z = west.z() - 2; z <= west.z() + 2; z++) {
					driver.markDirty(dimension, new Chunk(x, z));
				}
			}
			for (int pass = 0; pass < 200 && driver.queued() > 0; pass++) {
				driver.tick(server);
			}
			if (topology.status(dimension, boundary) == Status.RESOLVED) {
				break;
			}
		}
		if (driver.queued() > 0) {
			throw helper.assertionException("the capture left " + driver.queued() + " bands queued");
		}
		return new Fixture(topology, dimension, Identifier.parse(dimension), west, east, boundary);
	}

	private record Fixture(BorderTopology topology, String dimension, Identifier dimensionId, Chunk west, Chunk east,
					   Boundary boundary) {
	}

	/** Commit every member to one session through the ledger's real offer, readiness, stop and install phases. */
	private static void commitTo(OwnershipLedger ledger, Identifier dimension, Set<ChunkPos> chunks, SubServer owner,
			long tick) {
		var ready = new HashMap<ChunkPos, OwnershipLedger.Frontier>();
		var finalFrontiers = new HashMap<ChunkPos, OwnershipLedger.Frontier>();
		var stops = new HashMap<ChunkPos, Long>();
		for (var chunk : chunks) {
			ready.put(chunk, new OwnershipLedger.Frontier(tick, 0));
			finalFrontiers.put(chunk, new OwnershipLedger.Frontier(tick + 1, 0));
			stops.put(chunk, tick);
		}
		var offer = ledger.offer(new TransferUnit(dimension, chunks), RealServer.INSTANCE, owner, tick)
			.orElseThrow(() -> new IllegalStateException("the ledger refused the offer"));
		var stopped = new OwnershipLedger.FinalState(stops, new OwnershipLedger.Boundary(finalFrontiers),
			UUID.randomUUID());
		if (!ledger.ready(offer, owner, new OwnershipLedger.Boundary(ready), tick)) {
			throw new IllegalStateException("the ledger refused the readiness");
		}
		if (!ledger.requestStop(offer, true, tick)) throw new IllegalStateException("the ledger refused the stop");
		if (!ledger.sourceStopped(offer, RealServer.INSTANCE, stopped, tick)) {
			throw new IllegalStateException("the ledger refused the final state");
		}
		ledger.destinationInstalled(offer, owner, stopped, tick)
			.orElseThrow(() -> new IllegalStateException("the ledger refused the install"));
	}

	/** A round's facts for a stop recheck: who is claiming, where they stand, and whether a member is occupied. */
	private record StopFacts(Claimant claimant, Position claimantPosition, boolean occupied) implements Facts {
		@Override
		public List<Claimant> candidates() {
			return List.of(claimant);
		}

		@Override
		public boolean caughtUp(UUID sessionId, TransferUnit unit) {
			return claimant.sessionId().equals(sessionId);
		}

		@Override
		public boolean occupiedByVanillaPlayer(TransferUnit unit, ChunkPos member) {
			return occupied;
		}

		@Override
		public Position ownerPosition(UUID sessionId) {
			return claimantPosition;
		}
	}

	/** The occupant rule's live facts: one occupied member, and where the old owner's player stands. */
	private record OccupantFacts(ChunkPos occupied, Supplier<ChunkPos> owner) implements HandBackEligibility.Facts {
		@Override
		public ChunkPos ownerChunk(UUID sessionId, Identifier dimension) {
			return owner.get();
		}

		@Override
		public boolean unmoddedPlayerAt(Identifier dimension, ChunkPos chunk) {
			return occupied.equals(chunk);
		}
	}

	/** A round's facts held fixed, so the game test checks the sampling and the reservation, not the sync lane. */
	private record FixedFacts(Claimant claimant, Position position) implements Facts {
		@Override
		public List<Claimant> candidates() {
			return List.of(claimant);
		}

		@Override
		public boolean caughtUp(UUID sessionId, TransferUnit unit) {
			return claimant.sessionId().equals(sessionId);
		}

		@Override
		public boolean occupiedByVanillaPlayer(TransferUnit unit, ChunkPos member) {
			return false;
		}

		@Override
		public Position ownerPosition(UUID sessionId) {
			return position;
		}
	}
}
