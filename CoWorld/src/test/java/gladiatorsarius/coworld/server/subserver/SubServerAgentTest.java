package gladiatorsarius.coworld.server.subserver;

import gladiatorsarius.coworld.common.protocol.GroupPackets;
import net.minecraft.nbt.CompoundTag;
import gladiatorsarius.coworld.server.entity.EntityGroupInstall;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.OptionalLong;
import java.util.UUID;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import gladiatorsarius.coworld.common.protocol.SubServerLink;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SubServerAgentTest {
	/**
	 * A child that held the stop is the attempt's source, and the handover abort's confirmation is its to give. Without
	 * it the real server's coordinator waited on a confirmation its source had already earned and re-sent the abort
	 * every retry window for the life of the run.
	 */
	@Test
	void aChildThatHeldTheStopAnswersTheHandoverAbort() {
		assertEquals(new gladiatorsarius.coworld.common.protocol.HandoverPackets.AbortApplied(7L),
			SubServerAgent.abortAnswer(7L, true));
	}

	/**
	 * A child that was only the destination of the attempt never received its stop, so the destination half consumes the
	 * abort and the answer is not this child's: the real server's ledger refuses a confirmation from a role the attempt
	 * does not name as its source.
	 */
	@Test
	void aChildThatOnlyHeldTheDestinationDoesNotAnswer() {
		assertNull(SubServerAgent.abortAnswer(7L, false));
	}

	@Test
	void stopsWhenItsParentClosesStdin() throws Exception {
		AtomicInteger stops = new AtomicInteger();

		Thread lifeline = SubServerAgent.lifeline(new ByteArrayInputStream(new byte[0]), stops::incrementAndGet);
		lifeline.join(5_000);

		assertFalse(lifeline.isAlive());
		assertEquals(1, stops.get());
	}

	@Test
	void discardsInputBeforeStopping() throws Exception {
		AtomicInteger stops = new AtomicInteger();
		ByteArrayInputStream input = new ByteArrayInputStream("say hello\n".getBytes(StandardCharsets.UTF_8));

		SubServerAgent.lifeline(input, stops::incrementAndGet).join(5_000);

		assertEquals(0, input.available());
		assertEquals(1, stops.get());
	}

	@Test
	void dropsASilentStrayConnectionAndAcceptsTheRealClient() throws Exception {
		byte[] token = new byte[SubServerLink.TOKEN_BYTES];
		AtomicReference<Socket> accepted = new AtomicReference<>();
		try (ServerSocket listener = new ServerSocket(0, 4, InetAddress.getLoopbackAddress())) {
			Thread acceptor = new Thread(() -> {
				try {
					accepted.set(SubServerAgent.awaitLink(listener, token, 5_000, 100));
				} catch (Exception exception) {
					throw new AssertionError(exception);
				}
			});
			acceptor.start();
			try (Socket stray = new Socket(InetAddress.getLoopbackAddress(), listener.getLocalPort())) {
				stray.setSoTimeout(2_000);
				try (Socket client = new Socket(InetAddress.getLoopbackAddress(), listener.getLocalPort())) {
					client.setSoTimeout(2_000);
					OutputStream out = client.getOutputStream();
					SubServerLink.writeHello(out, token);
					SubServerLink.awaitAccept(client.getInputStream());
				}
				assertEquals(-1, stray.getInputStream().read());
			}
			acceptor.join(5_000);
			assertFalse(acceptor.isAlive());
			assertNotNull(accepted.get());
		}
	}

	@Test
	void givesUpWhenNobodyConnectsInTime() throws Exception {
		byte[] token = new byte[SubServerLink.TOKEN_BYTES];
		try (ServerSocket listener = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
			assertNull(SubServerAgent.awaitLink(listener, token, 50, 50));
		}
	}

	@Test
	void clearsTheHandshakeTimeoutOnTheAcceptedLink() throws Exception {
		byte[] token = new byte[SubServerLink.TOKEN_BYTES];
		try (ServerSocket listener = new ServerSocket(0, 2, InetAddress.getLoopbackAddress())) {
			Thread acceptor = new Thread(() -> {
				try (Socket accepted = SubServerAgent.awaitLink(listener, token, 5_000, 200)) {
					assertNotNull(accepted);
					assertEquals(0, accepted.getSoTimeout());
				} catch (Exception exception) {
					throw new AssertionError(exception);
				}
			});
			acceptor.start();
			try (Socket client = new Socket(InetAddress.getLoopbackAddress(), listener.getLocalPort())) {
				client.setSoTimeout(2_000);
				SubServerLink.writeHello(client.getOutputStream(), token);
				SubServerLink.awaitAccept(client.getInputStream());
			}
			acceptor.join(5_000);
			assertFalse(acceptor.isAlive());
		}
	}

	@Test
	void survivesAStrayThatConnectsAndClosesAtOnce() throws Exception {
		byte[] token = new byte[SubServerLink.TOKEN_BYTES];
		AtomicReference<Socket> accepted = new AtomicReference<>();
		try (ServerSocket listener = new ServerSocket(0, 4, InetAddress.getLoopbackAddress())) {
			Thread acceptor = new Thread(() -> {
				try {
					accepted.set(SubServerAgent.awaitLink(listener, token, 5_000, 200));
				} catch (Exception exception) {
					throw new AssertionError(exception);
				}
			});
			acceptor.start();
			new Socket(InetAddress.getLoopbackAddress(), listener.getLocalPort()).close();
			try (Socket client = new Socket(InetAddress.getLoopbackAddress(), listener.getLocalPort())) {
				client.setSoTimeout(2_000);
				SubServerLink.writeHello(client.getOutputStream(), token);
				SubServerLink.awaitAccept(client.getInputStream());
			}
			acceptor.join(5_000);
			assertFalse(acceptor.isAlive());
			assertNotNull(accepted.get());
		}
	}

	@Test
	void reportsNoTimeLeftAfterItsDeadline() {
		assertEquals(0, SubServerAgent.remainingMillis(1_000L, 1_000L));
		assertEquals(0, SubServerAgent.remainingMillis(1_000L, 2_000L));
		assertEquals(2, SubServerAgent.remainingMillis(1_500_000L, 1_000L));
		assertEquals(2_000, SubServerAgent.remainingMillis(2_000_000_000L, 0L));
	}

	@Test
	void onlyTheLaunchedChildTakesTheSubServerRole() {
		String previous = System.getProperty("coworld.role");
		try {
			System.clearProperty("coworld.role");
			assertFalse(SubServerAgent.isSubServerRole());

			System.setProperty("coworld.role", "subserver");
			assertTrue(SubServerAgent.isSubServerRole());
		} finally {
			if (previous == null) {
				System.clearProperty("coworld.role");
			} else {
				System.setProperty("coworld.role", previous);
			}
		}
	}

	private static final Identifier OVERWORLD = Identifier.parse("minecraft:overworld");
	private static final UUID LEAD = new UUID(0L, 0x11);

	private static GroupPackets.EntityGroupState group(long generation, long attempt, long completedTick) {
		return new GroupPackets.EntityGroupState(attempt, OVERWORLD, LEAD, new ChunkPos(0, 0), generation,
			completedTick, List.of(new GroupPackets.Member(LEAD, new byte[] {1})));
	}

	@Test
	void aGroupForAChunkThisChildDoesNotOwnIsRefused() {
		assertEquals(Optional.of(SubServerGroupInstall.Outcome.REFUSED_NOT_OWNED),
			SubServerAgent.refusal(OptionalLong.empty(), 7, false));
	}

	@Test
	void aGroupForAnotherGenerationOfAnOwnedChunkIsRefused() {
		assertEquals(Optional.of(SubServerGroupInstall.Outcome.REFUSED_NOT_OWNED),
			SubServerAgent.refusal(OptionalLong.of(6), 7, false));
	}

	@Test
	void aGroupForTheOwnedGenerationAtAPausedTailIsAccepted() {
		assertEquals(Optional.empty(), SubServerAgent.refusal(OptionalLong.of(7), 7, false));
	}

	@Test
	void aGroupAtATailThatIsHandlingATickIsRefusedEvenWhenOwned() {
		assertEquals(Optional.of(SubServerGroupInstall.Outcome.REFUSED_NOT_PAUSED),
			SubServerAgent.refusal(OptionalLong.of(7), 7, true));
	}

	@Test
	void anOwnershipRefusalWinsOverAHandlingTick() {
		assertEquals(Optional.of(SubServerGroupInstall.Outcome.REFUSED_NOT_OWNED),
			SubServerAgent.refusal(OptionalLong.of(6), 7, true));
	}

	@Test
	void theInstallAnswerNamesTheAttemptTheBoundaryAndTheVerdict() {
		var answer = SubServerAgent.answerTo(group(7, 3, 41), true);

		assertEquals(3L, answer.attemptId());
		assertEquals(OVERWORLD, answer.dimension());
		assertEquals(LEAD, answer.lead());
		assertEquals(7L, answer.generation());
		assertEquals(41L, answer.completedTick());
		assertTrue(answer.installed());
	}

	@Test
	void aFailedInstallAnswersThatItDidNotInstall() {
		assertFalse(SubServerAgent.answerTo(group(7, 3, 41), false).installed());
	}

	@Test
	void anInstallThatThrowsIsStillAnsweredFailed() {
		var answered = new ArrayList<GroupPackets.GroupInstalled>();

		assertThrows(IllegalStateException.class, () -> SubServerAgent.installAndAnswer(group(7, 3, 41),
			unused -> {
				throw new IllegalStateException("level gone");
			}, answered::add));

		assertEquals(1, answered.size(), "the answer is written before the failure reaches the drain's catch");
		assertEquals(3L, answered.getFirst().attemptId());
		assertFalse(answered.getFirst().installed());
	}

	@Test
	void everyInstallOutcomeIsAnsweredWithItsOwnVerdict() {
		var answered = new ArrayList<GroupPackets.GroupInstalled>();

		assertEquals(SubServerGroupInstall.Outcome.INSTALLED, SubServerAgent.installAndAnswer(group(7, 3, 41),
			unused -> SubServerGroupInstall.Outcome.INSTALLED, answered::add));
		assertEquals(SubServerGroupInstall.Outcome.REFUSED_NOT_OWNED, SubServerAgent.installAndAnswer(group(7, 3, 41),
			unused -> SubServerGroupInstall.Outcome.REFUSED_NOT_OWNED, answered::add));
		assertEquals(SubServerGroupInstall.Outcome.FAILED, SubServerAgent.installAndAnswer(group(7, 3, 41),
			unused -> SubServerGroupInstall.Outcome.FAILED, answered::add));

		assertEquals(List.of(true, false, false),
			answered.stream().map(GroupPackets.GroupInstalled::installed).toList());
	}

	@Test
	void installingOneGroupLeavesTheOtherGroupOfItsChunkInTheLevel() {
		// Two mobs in one chunk are two singleton groups with two transfers: the second install must not remove the
		// entity the first one installed.
		var slots = new InstallingSlots();
		var other = new UUID(0L, 0x99);

		assertEquals(EntityGroupInstall.Outcome.INSTALLED, SubServerAgent.installAt(slots,
			List.of(new GroupPackets.Member(LEAD, new byte[] {1}))));
		assertEquals(EntityGroupInstall.Outcome.INSTALLED, SubServerAgent.installAt(slots,
			List.of(new GroupPackets.Member(other, new byte[] {2}))));

		assertTrue(slots.holds(LEAD), "the first group's entity is still in the level");
		assertTrue(slots.holds(other));
	}

	@Test
	void aGroupTheIntakeHasNoRoomForIsAnsweredFailedAtOnce() {
		var intake = new SubServerGroupInstall(1);
		var answered = new ArrayList<GroupPackets.GroupInstalled>();

		assertTrue(SubServerAgent.acceptGroup(intake, group(7, 3, 41), answered::add));
		assertFalse(SubServerAgent.acceptGroup(intake, group(7, 4, 42), answered::add));

		assertEquals(1, answered.size(), "only the refused group is answered here");
		assertEquals(4L, answered.getFirst().attemptId());
		assertFalse(answered.getFirst().installed());
	}

	@Test
	void aMemberTheLevelAlreadyHoldsIsNotCreatedAgain() {
		var slots = new FakeSlots(Set.of(LEAD));

		assertEquals(Set.of(LEAD), SubServerAgent.presentMembers(slots, group(7, 3, 41).members()).keySet());
	}

	@Test
	void aFailedInstallPutsBackTheMemberItTookOut() {
		var slots = new FakeSlots(Set.of(LEAD));
		var members = List.of(new GroupPackets.Member(LEAD, new byte[] {1}),
			new GroupPackets.Member(new UUID(0L, 0x22), new byte[] {2}));

		var outcome = SubServerAgent.installAt(slots, members);

		assertEquals(EntityGroupInstall.Outcome.FAILED, outcome);
		assertTrue(slots.restored.contains(LEAD), "the member the install removed is back");
	}

	@Test
	void aRepeatInstallAsksPresenceAndCapturesNoState() {
		// The group is all here: the repeated attempt whose answer was lost. Presence is asked, state is not read.
		var slots = new FakeSlots(Set.of(LEAD, new UUID(0L, 0x22)));

		assertEquals(EntityGroupInstall.Outcome.INSTALLED, SubServerAgent.installAt(slots,
			List.of(new GroupPackets.Member(LEAD, new byte[] {1}),
				new GroupPackets.Member(new UUID(0L, 0x22), new byte[] {2}))));

		assertEquals(0, slots.captures, "the idempotent path costs a lookup per member and no capture");
	}

	@Test
	void aFailedInstallPutsBackEveryMemberItTookOutInOneCall() {
		// A vehicle and its passenger are both present at the destination, so a rollback that restored them one at a
		// time in map order could put the passenger back before the vehicle it rides.
		var passenger = new UUID(0L, 0x22);
		var missing = new UUID(0L, 0x33);
		var slots = new FakeSlots(Set.of(LEAD, passenger));
		var members = List.of(new GroupPackets.Member(LEAD, new byte[] {1}),
			new GroupPackets.Member(passenger, new byte[] {2}), new GroupPackets.Member(missing, new byte[] {3}));

		assertEquals(EntityGroupInstall.Outcome.FAILED, SubServerAgent.installAt(slots, members));

		assertEquals(List.of(Set.of(LEAD, passenger)), slots.restores,
			"one call with both members, so the seam can create them all before it attaches any link");
	}

	@Test
	void aMemberTheLevelDoesNotHoldIsNotReportedAsPresent() {
		var slots = new FakeSlots(Set.of());

		assertEquals(Set.of(), SubServerAgent.presentMembers(slots, group(7, 3, 41).members()).keySet());
	}

	/** The first byte of a member state that stands for a payload naming a player. */
	private static final byte FORGED_PLAYER = 0x7D;

	@Test
	void aGroupThatWouldRemoveAPlayerIsRefusedBeforeAnyMemberIsRemoved() {
		// The destination holds a player under one member's identity. A player cannot be recreated from group bytes, so
		// the refusal has to come before the first removal: otherwise the player is gone and nothing puts it back.
		var player = new UUID(0L, 0x22);
		var slots = new InstallingSlots(Set.of(player));
		SubServerAgent.installAt(slots, List.of(new GroupPackets.Member(LEAD, new byte[] {1})));
		slots.removed.clear();

		var outcome = SubServerAgent.installAt(slots,
			List.of(new GroupPackets.Member(LEAD, new byte[] {1}), new GroupPackets.Member(player, new byte[] {2})));

		assertEquals(EntityGroupInstall.Outcome.FAILED, outcome);
		assertTrue(slots.removed.isEmpty(), "nothing was taken out for a group that cannot be installed");
		assertTrue(slots.holds(LEAD), "the destination still holds what it held");
	}

	@Test
	void aGroupNamingAPlayerIsRefusedEvenWhenTheDestinationHoldsEveryMember() {
		// The case the game test found: every member is here, and the payload for one of them names a player. The
		// all-present answer must not win over the payload rule, and the members here must be left where they are.
		var slots = new InstallingSlots();
		var other = new UUID(0L, 0x22);
		assertEquals(EntityGroupInstall.Outcome.INSTALLED, SubServerAgent.installAt(slots,
			List.of(new GroupPackets.Member(LEAD, new byte[] {1}), new GroupPackets.Member(other, new byte[] {2}))));
		slots.removed.clear();

		var outcome = SubServerAgent.installAt(slots,
			List.of(new GroupPackets.Member(LEAD, new byte[] {1}), new GroupPackets.Member(other, new byte[] {FORGED_PLAYER})));

		assertEquals(EntityGroupInstall.Outcome.FAILED, outcome);
		assertTrue(slots.removed.isEmpty(), "nothing was taken out");
		assertTrue(slots.holds(LEAD) && slots.holds(other), "both members are still here");
	}

	@Test
	void aGroupThatWouldRemoveAPlayerIsRefusedEvenWhenThePayloadClaimsAnotherType() {
		// The forged payload says nothing about a player: the question is what the destination holds under that
		// identity, so a payload claiming an armour stand cannot take the player out.
		var player = new UUID(0L, 0x22);
		var slots = new InstallingSlots(Set.of(player));
		var outcome = SubServerAgent.installAt(slots,
			List.of(new GroupPackets.Member(LEAD, new byte[] {1}), new GroupPackets.Member(player, new byte[] {9})));

		assertEquals(EntityGroupInstall.Outcome.FAILED, outcome);
		assertTrue(slots.removed.isEmpty());
		assertTrue(slots.holdsPlayer(player), "the player is still there");
	}

	/** Slots that keep what they install, so two installs into one chunk can be observed side by side. */
	private static final class InstallingSlots implements EntityGroupInstall.Slots {
		private final Set<UUID> held = new HashSet<>();
		private final Set<UUID> players;
		private final List<UUID> removed = new ArrayList<>();

		private InstallingSlots() {
			this(Set.of());
		}

		private InstallingSlots(Set<UUID> players) {
			this.players = Set.copyOf(players);
		}

		@Override
		public List<CompoundTag> admit(List<GroupPackets.Member> members) {
			var admitted = new ArrayList<CompoundTag>();
			for (GroupPackets.Member member : members) {
				if (member.data().length > 0 && member.data()[0] == FORGED_PLAYER) {
					throw new IllegalStateException("a player is not a group member: " + member.uuid());
				}
				admitted.add(new CompoundTag());
			}
			return admitted;
		}

		@Override
		public void install(List<GroupPackets.Member> members, List<CompoundTag> admitted) {
			for (GroupPackets.Member member : members) held.add(member.uuid());
		}

		@Override
		public boolean holds(UUID member) {
			return held.contains(member) && !players.contains(member);
		}

		@Override
		public boolean holdsPlayer(UUID member) {
			return players.contains(member);
		}

		@Override
		public Optional<byte[]> resident(UUID member) {
			return held.contains(member) ? Optional.of(new byte[] {1}) : Optional.empty();
		}

		@Override
		public void remove(UUID member) {
			removed.add(member);
			held.remove(member);
		}

		@Override
		public void restoreAll(Map<UUID, byte[]> states) {
			held.addAll(states.keySet());
		}
	}

	private static final class FakeSlots implements EntityGroupInstall.Slots {
		private final Set<UUID> held;


		private final Set<UUID> restored = new HashSet<>();
		private final List<Set<UUID>> restores = new ArrayList<>();
		private int captures;

		private FakeSlots(Set<UUID> held) {
			this.held = new HashSet<>(held);
		}

		@Override
		public List<CompoundTag> admit(List<GroupPackets.Member> members) {
			return members.stream().map(member -> new CompoundTag()).toList();
		}

		@Override
		public void install(List<GroupPackets.Member> members, List<CompoundTag> admitted) {
			throw new IllegalStateException("nothing is installed here");
		}

		@Override
		public boolean holds(UUID member) {
			return held.contains(member);
		}

		@Override
		public boolean holdsPlayer(UUID member) {
			return false;
		}

		@Override
		public Optional<byte[]> resident(UUID member) {
			captures++;
			return held.contains(member) ? Optional.of(new byte[] {1}) : Optional.empty();
		}

		@Override
		public void remove(UUID member) {
			held.remove(member);
		}

		@Override
		public void restoreAll(Map<UUID, byte[]> states) {
			restored.addAll(states.keySet());
			restores.add(Set.copyOf(states.keySet()));
		}
	}
}
