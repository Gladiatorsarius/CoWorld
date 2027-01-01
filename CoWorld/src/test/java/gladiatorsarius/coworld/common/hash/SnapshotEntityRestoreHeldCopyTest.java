package gladiatorsarius.coworld.common.hash;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Whether a copy this level holds in another chunk may be taken out for a snapshot, or refuses it.
 *
 * <p>The rule is the one run 53059787030 needed: a cow installed in `1,-1` at tick 2719 refused a later attempt's `1,0`
 * at tick 2852 forever, because the level held the identity elsewhere and never asked which copy was newer. What this
 * test pins is only the decision - the boundary comparison and the three cases that stay refusals - because removing the
 * held copy before the add needs a live level and is proven by the install game tests.
 */
class SnapshotEntityRestoreHeldCopyTest {
	private static final SnapshotEntityRestore.Boundary INSTALLED = new SnapshotEntityRestore.Boundary(2719L, 0L);

	@Test
	void aNewerTickMovesTheHeldCopy() {
		assertEquals(SnapshotEntityRestore.HeldCopy.RELOCATE,
			SnapshotEntityRestore.decideHeldCopy(false, false, Optional.of(INSTALLED),
				new SnapshotEntityRestore.Boundary(2852L, 1L), true));
	}

	@Test
	void aNewerVersionAtTheSameTickMovesTheHeldCopy() {
		assertEquals(SnapshotEntityRestore.HeldCopy.RELOCATE,
			SnapshotEntityRestore.decideHeldCopy(false, false, Optional.of(INSTALLED),
				new SnapshotEntityRestore.Boundary(2719L, 1L), true));
	}

	@Test
	void theSameBoundaryRefuses() {
		assertEquals(SnapshotEntityRestore.HeldCopy.REFUSE,
			SnapshotEntityRestore.decideHeldCopy(false, false, Optional.of(INSTALLED), INSTALLED, true));
	}

	@Test
	void anOlderVersionAtTheSameTickRefuses() {
		assertEquals(SnapshotEntityRestore.HeldCopy.REFUSE,
			SnapshotEntityRestore.decideHeldCopy(false, false, Optional.of(new SnapshotEntityRestore.Boundary(2719L, 2L)),
				INSTALLED, true));
	}

	@Test
	void anOlderTickRefuses() {
		assertEquals(SnapshotEntityRestore.HeldCopy.REFUSE,
			SnapshotEntityRestore.decideHeldCopy(false, false, Optional.of(new SnapshotEntityRestore.Boundary(2852L, 0L)),
				INSTALLED, true));
	}

	@Test
	void aChunkWithNoAnchorRefusesEvenAgainstAnOlderCopy() {
		assertEquals(SnapshotEntityRestore.HeldCopy.REFUSE,
			SnapshotEntityRestore.decideHeldCopy(false, false, Optional.empty(),
				new SnapshotEntityRestore.Boundary(2852L, 1L), true));
	}

	@Test
	void aCopyAlreadyRemovedThereRefuses() {
		assertEquals(SnapshotEntityRestore.HeldCopy.REFUSE,
			SnapshotEntityRestore.decideHeldCopy(true, false, Optional.of(INSTALLED),
				new SnapshotEntityRestore.Boundary(2852L, 1L), true));
	}

	@Test
	void aCopyTiedToAnEntityStayingBehindRefuses() {
		assertEquals(SnapshotEntityRestore.HeldCopy.REFUSE,
			SnapshotEntityRestore.decideHeldCopy(false, true, Optional.of(INSTALLED),
				new SnapshotEntityRestore.Boundary(2852L, 1L), true));
	}

	@Test
	void aCopyTiedToAnEntityStayingBehindRefusesEvenWhenTheSnapshotIsNewerAndTheChunkUnowned() {
		// The other direction of the passenger gap: the copy is the passenger, its vehicle is not in this snapshot, and
		// moving it would discard it out of a vehicle that stays. Neither a newer boundary nor an unowned chunk changes
		// that, which is why the link is checked before either.
		assertEquals(SnapshotEntityRestore.HeldCopy.REFUSE,
			SnapshotEntityRestore.decideHeldCopy(false, true, Optional.empty(),
				new SnapshotEntityRestore.Boundary(2852L, 1L), false));
	}

	@Test
	void aCopyWhoseLinksAreAllInTheSnapshotMoves() {
		// A vehicle this snapshot carries is installed with it, so the held copy can leave: the link is not lost.
		assertEquals(SnapshotEntityRestore.HeldCopy.RELOCATE,
			SnapshotEntityRestore.decideHeldCopy(false, false, Optional.of(INSTALLED),
				new SnapshotEntityRestore.Boundary(2852L, 1L), true));
	}

	@Test
	void aSnapshotWithNoStatedBoundaryRefuses() {
		assertEquals(SnapshotEntityRestore.HeldCopy.REFUSE,
			SnapshotEntityRestore.decideHeldCopy(false, false, Optional.of(INSTALLED), null, true));
	}

	@Test
	void theDetailNamesBothBoundariesWhenThereIsNoAnchor() {
		assertEquals("copy=live owned=true anchor=none incoming=2852.1",
			SnapshotEntityRestore.heldCopyDetail(false, false, Optional.empty(),
				new SnapshotEntityRestore.Boundary(2852L, 1L), true));
	}

	@Test
	void theDetailNamesTheAnchorAndTheSnapshotBoundary() {
		assertEquals("copy=live owned=true anchor=2719.0 incoming=2852.1",
			SnapshotEntityRestore.heldCopyDetail(false, false, Optional.of(INSTALLED),
				new SnapshotEntityRestore.Boundary(2852L, 1L), true));
	}

	@Test
	void theDetailSaysWhenTheCopyIsRemovedOrCarrying() {
		assertEquals("copy=removed owned=true anchor=2719.0 incoming=2852.1",
			SnapshotEntityRestore.heldCopyDetail(true, false, Optional.of(INSTALLED),
				new SnapshotEntityRestore.Boundary(2852L, 1L), true));
		assertEquals("copy=linked owned=true anchor=none incoming=none",
			SnapshotEntityRestore.heldCopyDetail(false, true, Optional.empty(), null, true));
	}

	@Test
	void aCopyInAChunkThisLevelDoesNotOwnIsTheOlderOneWhateverItsAnchor() {
		// The chunk was installed and given back, so the anchor is gone and the source owns it now: the snapshot is the
		// authority there, and the copy the level still holds is what it had before the hand-back.
		assertEquals(SnapshotEntityRestore.HeldCopy.RELOCATE,
			SnapshotEntityRestore.decideHeldCopy(false, false, Optional.empty(),
				new SnapshotEntityRestore.Boundary(2852L, 1L), false));
	}

	@Test
	void aCopyInAChunkThisLevelOwnsStillNeedsAProvablyOlderAnchor() {
		assertEquals(SnapshotEntityRestore.HeldCopy.REFUSE,
			SnapshotEntityRestore.decideHeldCopy(false, false, Optional.empty(),
				new SnapshotEntityRestore.Boundary(2852L, 1L), true));
	}

	@Test
	void aNegativeBoundaryIsRefusedAtConstruction() {
		org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
			() -> new SnapshotEntityRestore.Boundary(-1L, 0L));
	}
}
