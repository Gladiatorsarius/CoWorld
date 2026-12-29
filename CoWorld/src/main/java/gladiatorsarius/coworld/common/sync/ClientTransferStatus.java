package gladiatorsarius.coworld.common.sync;

/** Where a client's world transfer is, as the launch gate reads it. */
public enum ClientTransferStatus {
	/** No manifest was offered, so nothing about the world is known and nothing is refused. */
	NONE,
	/** A manifest was offered and its parts are still arriving. */
	RECEIVING,
	/** Every entry verified and the world is in the level directory. */
	INSTALLED,
	/** The transfer or the install failed; the launch may not proceed on this world. */
	REFUSED
}
