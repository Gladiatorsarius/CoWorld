package gladiatorsarius.coworld.common.sync;

import java.util.Arrays;

/**
 * What a client holds of a world manifest: for each entry it has bytes of, how many of that entry's stored bytes are
 * on its disk.
 *
 * <p>The count is what makes an answer resumable. An entry whose bytes are all there is held and never travels again;
 * an entry that is only part way there is where the next send starts, because one answer to a have-list carries a
 * bounded number of bytes and an entry larger than that bound is cut inside the entry. Without the count the sender
 * could only start an entry at its first byte, which the receiver refuses, so a cut inside an entry would be a transfer
 * that never finishes.
 *
 * <p>The indexes are ascending and unique, so the sender can walk the manifest and this answer together without
 * building a set. Nothing here checks a count against the manifest: a count larger than the entry's stored length is
 * the sender's refusal, because only the manifest knows that length.
 */
public record WorldHave(int[] entryIndexes, long[] heldBytes) {
	public WorldHave {
		if (entryIndexes == null || heldBytes == null) {
			throw new IllegalArgumentException("invalid world have");
		}
		if (entryIndexes.length != heldBytes.length) {
			throw new IllegalArgumentException("world have names " + entryIndexes.length + " entries and "
				+ heldBytes.length + " byte counts");
		}
		int previous = -1;
		for (int position = 0; position < entryIndexes.length; position++) {
			int index = entryIndexes[position];
			if (index < 0 || index <= previous) {
				throw new IllegalArgumentException("invalid world have entry index " + index);
			}
			if (heldBytes[position] < 0) {
				throw new IllegalArgumentException("negative world have byte count " + heldBytes[position]);
			}
			previous = index;
		}
		entryIndexes = entryIndexes.clone();
		heldBytes = heldBytes.clone();
	}

	/** The answer of a client that holds nothing, which is what a first launch sends. */
	public static WorldHave none() {
		return new WorldHave(new int[0], new long[0]);
	}

	@Override
	public int[] entryIndexes() {
		return entryIndexes.clone();
	}

	@Override
	public long[] heldBytes() {
		return heldBytes.clone();
	}

	/** How many entries this answer names. */
	public int count() {
		return entryIndexes.length;
	}

	/** How many bytes of one entry this answer names, or zero when it does not name it at all. */
	public long bytesOf(int index) {
		int position = Arrays.binarySearch(entryIndexes, index);
		return position < 0 ? 0L : heldBytes[position];
	}

	/** Whether this answer names every stored byte of one entry, which is what makes the entry held. */
	public boolean holdsAll(int index, long storedLength) {
		return bytesOf(index) >= storedLength;
	}
}
