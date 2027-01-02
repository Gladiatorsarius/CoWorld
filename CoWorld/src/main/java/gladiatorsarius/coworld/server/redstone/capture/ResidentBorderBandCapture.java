package gladiatorsarius.coworld.server.redstone.capture;

import gladiatorsarius.coworld.server.redstone.BandFactSource;
import gladiatorsarius.coworld.server.redstone.BandFacts;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Boundary;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Chunk;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Position;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Revision;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Summary;
import gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry.Identity;
import gladiatorsarius.coworld.server.redstone.VanillaPistonMoveFootprint;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

/** Reads one completed native chunk's border band without looking up neighbors. */
public final class ResidentBorderBandCapture {
	private static final String AIR = "minecraft:air";

	private ResidentBorderBandCapture() {}

	/** Native game time is independent of the caller's owner generation and topology version. */
	public record Request(String dimension, Boundary boundary, Chunk chunk, Revision revision, Identity rules,
			long completedGameTime) {
		public Request {
			Objects.requireNonNull(dimension);
			Objects.requireNonNull(boundary);
			Objects.requireNonNull(chunk);
			Objects.requireNonNull(revision);
			Objects.requireNonNull(rules);
		}
	}

	/**
	 * Call synchronously at the real completed native level tail. {@code verifiedTail} must independently
	 * verify that exact tail and the current owner generation, version and rule identity for this request,
	 * and that relevant pending mutations cannot change the band during the read. Thread, game-time,
	 * handling and residency checks do not prove the actual tail, tick progress or ownership themselves.
	 * The proof and adapter must be read-only. The adapter returns a nonblank token for a known state or
	 * null for unsupported input. It may use the reserved {@code minecraft:air} token only for native air
	 * it knows is equivalent to omitted air for this rule identity. No registry coverage is established here.
	 * Only the target's resident chunk and sections are inspected; no neighbor or world-block lookup occurs.
	 */
	public static Optional<Summary> captureAtTickTail(ServerLevel level, LevelChunk target, Request request,
			Predicate<Request> verifiedTail, Function<BlockState, String> adapter) {
		return captureAtTickTail(level, target, request, verifiedTail, adapter, null);
	}

	/**
	 * The same completed-state capture plus the band's native facts. {@code facts} must be bound to this
	 * same resident chunk, and every fact it plans must name cells of this summary's two band columns;
	 * a source bound elsewhere or a plan that reaches outside refuses the whole band.
	 *
	 * <p>Containment is structural rather than a proof about each predicate: a fact is read through the
	 * resident chunk, which cannot load a chunk, consult the world or reach a neighbour, and in-chunk
	 * validation keeps its masked coordinates from aliasing another chunk. What keeps the answers honest
	 * inside those bounds is the certified set: only blocks whose predicates are known to read just the
	 * state they are called on, the state at the query position and the block entity at the query position
	 * carry facts. A certified block whose predicate reads further would give a plausible wrong answer
	 * instead of a refusal, so the certified set is the claim to keep re-verifying per game version.
	 */
	public static Optional<Summary> captureAtTickTail(ServerLevel level, LevelChunk target, Request request,
			Predicate<Request> verifiedTail, Function<BlockState, String> adapter, BandFactSource facts) {
		return captureAtTickTail(level, target, request, verifiedTail, adapter, facts, List.of());
	}

	/**
	 * The same capture with the proposal layer the pending piston moves left for this boundary. Each of
	 * {@code proposals} is a footprint the adapter proved, and the ones naming this boundary become part of the
	 * summary, so the side that evaluates the
	 * boundary binds the proposal the capture was taken beside instead of a second copy of it.
	 */
	public static Optional<Summary> captureAtTickTail(ServerLevel level, LevelChunk target, Request request,
			Predicate<Request> verifiedTail, Function<BlockState, String> adapter, BandFactSource facts,
			List<VanillaPistonMoveFootprint.Footprint> proposals) {
		return captureVerified(() -> matches(level, target, request), () -> verifiedTail.test(request),
			() -> captureBand(request, level.getMinY(), level.getHeight(), target.getSections(), adapter, facts,
				proposals));
	}

	/** Why the last capture on this thread published nothing, so a refusal can name its cause. */
	private static final ThreadLocal<String> LAST_REFUSAL = new ThreadLocal<>();

	/** The reason the last capture on this thread refused, or null when the last one published a band. */
	public static String lastRefusal() {
		return LAST_REFUSAL.get();
	}

	/** Records why a capture outside this class refused, so the driver's line names one reason for every path. */
	static void noteRefusal(String reason) {
		LAST_REFUSAL.set(reason);
	}

	/**
	 * Forgets the reason of the previous capture on this thread. A capture that answers nothing without going through
	 * this class, or one that throws, leaves no reason of its own, and the driver would otherwise name the last one it
	 * saw - a stale "resident:" there retires a chunk that is loaded.
	 */
	public static void clearRefusal() {
		LAST_REFUSAL.remove();
	}

	private static Optional<Summary> refuse(String reason) {
		LAST_REFUSAL.set(reason);
		return Optional.empty();
	}

	static Optional<Summary> captureVerified(BooleanSupplier nativeMatches, BooleanSupplier callerVerified,
			Supplier<Optional<Summary>> capture) {
		if (!nativeMatches.getAsBoolean()) return refuse("tail: the level moved off the requested tail");
		if (!callerVerified.getAsBoolean()) return refuse("tail: the caller could not verify this tail");
		var result = capture.get();
		if (result.isEmpty()) return result;
		if (!nativeMatches.getAsBoolean() || !callerVerified.getAsBoolean()) {
			return refuse("tail: the level moved while the band was read");
		}
		LAST_REFUSAL.remove();
		return result;
	}

	private static boolean matches(ServerLevel level, LevelChunk target, Request request) {
		var server = level.getServer();
		if (!server.isSameThread() || level.isHandlingTick() || level.isDebug()
			|| request.completedGameTime() < 0 || level.getGameTime() != request.completedGameTime()
			|| !request.dimension().equals(level.dimension().identifier().toString())
			|| server.getLevel(level.dimension()) != level || target.getLevel() != level
			|| target.getMinY() != level.getMinY() || target.getHeight() != level.getHeight()) {
			return false;
		}
		var position = target.getPos();
		return position.x() == request.chunk().x() && position.z() == request.chunk().z()
			&& level.getChunkSource().getChunkNow(position.x(), position.z()) == target;
	}

	// Native sections are indexed bottom-up. Read their palettes directly: a missing section is not air.
	static Optional<Summary> captureBand(Request request, int minY, int height, LevelChunkSection[] sections,
			Function<BlockState, String> adapter) {
		return captureBand(request, minY, height, sections, adapter, null);
	}

	static Optional<Summary> captureBand(Request request, int minY, int height, LevelChunkSection[] sections,
			Function<BlockState, String> adapter, BandFactSource facts) {
		return captureBand(request, minY, height, sections, adapter, facts, List.of());
	}

	static Optional<Summary> captureBand(Request request, int minY, int height, LevelChunkSection[] sections,
			Function<BlockState, String> adapter, BandFactSource facts,
			List<VanillaPistonMoveFootprint.Footprint> proposals) {
		var boundary = request.boundary();
		var chunk = request.chunk();
		boolean first = chunk.equals(boundary.first());
		if ((!first && !chunk.equals(boundary.second())) || height <= 0 || (height & 15) != 0
			|| (minY & 15) != 0 || (long) minY + height > Integer.MAX_VALUE || sections.length != height / 16) {
			return refuse("geometry: the band does not fit the level's height");
		}
		boolean xBand = boundary.first().x() != boundary.second().x();
		int edge = first ? 14 : 0;
		int minX = xBand ? edge : 0, maxX = xBand ? edge + 2 : 16;
		int minZ = xBand ? 0 : edge, maxZ = xBand ? 16 : edge + 2;
		int originX = chunk.x() << 4, originZ = chunk.z() << 4;
		var states = new HashMap<Position, String>();
		for (int i = 0; i < sections.length; i++) {
			var section = sections[i];
			if (section == null) return refuse("sections: a section of the band is missing");
			int sectionY = minY + i * 16;
			for (int y = 0; y < 16; y++) {
				for (int z = minZ; z < maxZ; z++) {
					for (int x = minX; x < maxX; x++) {
						var state = section.getBlockState(x, y, z);
						if (state == null) return refuse("states: a cell of the band has no state");
						var token = adapter.apply(state);
						if (token == null || token.isBlank()) return refuse("tokens: a state has no canonical token");
						if (AIR.equals(token)) {
							if (!state.isAir()) return refuse("tokens: an air token stands for a non-air state");
						} else {
							states.put(new Position(originX + x, sectionY + y, originZ + z), token);
						}
					}
				}
			}
		}
		var bandFacts = facts == null ? BandFacts.NONE : captureFacts(request, minY, minY + height, states, facts);
		if (bandFacts == null) return refuse("facts: the plan was refused or reached outside the band");
		// A proposal that does not name this boundary is not this capture's layer: the band carries the moves that
		// touch it, which is the same rule the evaluation applies.
		var layer = new ArrayList<VanillaPistonMoveFootprint.Footprint>(proposals.size());
		for (var proposal : proposals) {
			if (proposal != null && proposal.bands().containsKey(boundary)) layer.add(proposal);
		}
		return Optional.of(new Summary(request.dimension(), boundary, chunk, request.revision(), request.rules(),
			minY, minY + height, states, bandFacts, layer));
	}

	/**
	 * Facts belong to the same completed tail as the tokens. A plan that names a state, query or further
	 * read outside this summary's two band columns is a containment failure, so the band is not published.
	 */
	private static BandFacts captureFacts(Request request, int minY, int maxYExclusive, Map<Position, String> states,
			BandFactSource source) {
		if (!request.chunk().equals(source.chunk())) return null;
		var answers = new HashMap<BandFacts.Fact, BandFacts.Answer>();
		var blockEntities = new HashMap<Position, BandFacts.BlockEntityShape>();
		try {
			var plan = source.plan(states, minY, maxYExclusive);
			if (plan == null) return null;
			for (var planned : plan) {
				if (planned == null || !contained(request, minY, maxYExclusive, planned.fact())
					|| !contained(request, minY, maxYExclusive, planned.reads())) return null;
				var answer = source.read(planned.fact());
				answers.put(planned.fact(), answer == null ? BandFacts.Answer.unknown() : answer);
			}
			for (var position : states.keySet()) {
				var shape = source.blockEntity(position);
				if (shape != null) blockEntities.put(position, shape);
			}
		} catch (BandFactSource.UnreadableFacts unreadable) {
			return null;
		}
		return new BandFacts(answers, blockEntities, Map.of(), true);
	}

	private static boolean contained(Request request, int minY, int maxYExclusive, BandFacts.Fact fact) {
		return inside(request, minY, maxYExclusive, fact.state())
			&& inside(request, minY, maxYExclusive, fact.queryPosition());
	}

	private static boolean contained(Request request, int minY, int maxYExclusive, List<Position> reads) {
		for (var position : reads) {
			if (!inside(request, minY, maxYExclusive, position)) return false;
		}
		return true;
	}

	private static boolean inside(Request request, int minY, int maxYExclusive, Position position) {
		return position.y() >= minY && position.y() < maxYExclusive
			&& request.boundary().includes(request.chunk(), position);
	}
}
