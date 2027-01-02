package gladiatorsarius.coworld.common;

import gladiatorsarius.coworld.common.hash.NativeTailCapture;
import gladiatorsarius.coworld.common.log.CoWorldLog;
import gladiatorsarius.coworld.common.protocol.CoWorldPackets;
import gladiatorsarius.coworld.common.protocol.CyclePackets;
import gladiatorsarius.coworld.common.protocol.GroupPackets;
import gladiatorsarius.coworld.common.protocol.HandoverPackets;
import gladiatorsarius.coworld.common.protocol.HandoverShadowPackets;
import gladiatorsarius.coworld.common.protocol.InputPackets;
import gladiatorsarius.coworld.common.protocol.ConsolidationPackets;
import gladiatorsarius.coworld.common.protocol.RedstonePackets;
import gladiatorsarius.coworld.common.protocol.SnapshotPackets;
import gladiatorsarius.coworld.common.protocol.RejoinPackets;
import gladiatorsarius.coworld.common.protocol.SyncPackets;
import gladiatorsarius.coworld.common.simdistance.SimulationDistanceUpdate;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;

import net.minecraft.resources.Identifier;

public class CoWorldCommon implements ModInitializer {
	public static final String MOD_ID = "coworld";

	/**
	 * The mod's own version, as the jar's {@code fabric.mod.json} carries it.
	 *
	 * <p>It lives here rather than beside the shared defaults because reading it needs the loader: the
	 * defaults are plain constants a unit test can measure, and a method that calls into FabricLoader
	 * cannot be reached outside the game.
	 */
	public static String releaseVersion() {
		return FabricLoader.getInstance()
			.getModContainer(MOD_ID)
			.map(container -> container.getMetadata().getVersion().getFriendlyString())
			.orElseThrow(() -> new IllegalStateException("coworld mod metadata is unavailable"));
	}

	@Override
	public void onInitialize() {
		PayloadTypeRegistry.serverboundPlay().registerLarge(CoWorldPackets.Hello.TYPE, CoWorldPackets.Hello.CODEC,
			CoWorldPackets.HELLO_PAYLOAD_LIMIT);
		PayloadTypeRegistry.clientboundPlay().register(CoWorldPackets.Accept.TYPE, CoWorldPackets.Accept.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(CoWorldPackets.Decline.TYPE, CoWorldPackets.Decline.CODEC);
		PayloadTypeRegistry.clientboundPlay().registerLarge(SyncPackets.WorldManifest.TYPE,
			SyncPackets.WorldManifest.CODEC, SyncPackets.SYNC_MANIFEST_LIMIT);
		PayloadTypeRegistry.clientboundPlay().registerLarge(SyncPackets.SyncManifest.TYPE,
			SyncPackets.SyncManifest.CODEC, SyncPackets.SYNC_MANIFEST_LIMIT);
		PayloadTypeRegistry.clientboundPlay().register(SyncPackets.SyncFilePart.TYPE,
			SyncPackets.SyncFilePart.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(CoWorldPackets.SubServerState.TYPE,
			CoWorldPackets.SubServerState.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(SyncPackets.SyncWorldPart.TYPE,
			SyncPackets.SyncWorldPart.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(SyncPackets.SyncWorldHave.TYPE,
			SyncPackets.SyncWorldHave.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(SyncPackets.SyncCacheStatus.TYPE,
			SyncPackets.SyncCacheStatus.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(SyncPackets.SyncAdmissionResult.TYPE,
			SyncPackets.SyncAdmissionResult.CODEC);
		// The same payload travels the other way so a server can state why an admission ended: a client that is only
		// disconnected waits for a manifest it will never see.
		PayloadTypeRegistry.clientboundPlay().register(SyncPackets.SyncAdmissionResult.TYPE,
			SyncPackets.SyncAdmissionResult.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(InputPackets.Delivery.TYPE, InputPackets.Delivery.CODEC);
		// Where a frozen player is, from the child that simulates them, relayed up by that player's own client.
		PayloadTypeRegistry.serverboundPlay().register(gladiatorsarius.coworld.common.protocol.PlayerPosition.TYPE,
			gladiatorsarius.coworld.common.protocol.PlayerPosition.CODEC);
		// A player's state coming home from the child that was publishing it, relayed up by that player's own client.
		PayloadTypeRegistry.serverboundPlay().registerLarge(
			gladiatorsarius.coworld.common.protocol.PlayerStatePackets.Transfer.TYPE,
			gladiatorsarius.coworld.common.protocol.PlayerStatePackets.Transfer.CODEC,
			gladiatorsarius.coworld.common.protocol.PlayerStatePackets.TRANSFER_PAYLOAD_LIMIT);
		// And down to the child that has to become authoritative for that player.
		PayloadTypeRegistry.clientboundPlay().registerLarge(
			gladiatorsarius.coworld.common.protocol.PlayerStatePackets.Transfer.TYPE,
			gladiatorsarius.coworld.common.protocol.PlayerStatePackets.Transfer.CODEC,
			gladiatorsarius.coworld.common.protocol.PlayerStatePackets.TRANSFER_PAYLOAD_LIMIT);
		// And the word that a child no longer simulates that player.
		PayloadTypeRegistry.clientboundPlay().register(
			gladiatorsarius.coworld.common.protocol.PlayerRelease.TYPE,
			gladiatorsarius.coworld.common.protocol.PlayerRelease.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(InputPackets.Watermark.TYPE, InputPackets.Watermark.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(RejoinPackets.ChunkHashes.TYPE,
			RejoinPackets.ChunkHashes.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(RejoinPackets.ChunkAnswers.TYPE,
			RejoinPackets.ChunkAnswers.CODEC);
		PayloadTypeRegistry.clientboundPlay().registerLarge(SnapshotPackets.Snapshot.TYPE,
			SnapshotPackets.Snapshot.CODEC, SnapshotPackets.SNAPSHOT_LIMIT);
		PayloadTypeRegistry.clientboundPlay().register(SnapshotPackets.SnapshotPart.TYPE,
			SnapshotPackets.SnapshotPart.CODEC);
		PayloadTypeRegistry.serverboundPlay().registerLarge(SnapshotPackets.Snapshot.TYPE,
			SnapshotPackets.Snapshot.CODEC, SnapshotPackets.SNAPSHOT_LIMIT);
		PayloadTypeRegistry.serverboundPlay().register(SnapshotPackets.SnapshotPart.TYPE,
			SnapshotPackets.SnapshotPart.CODEC);
		PayloadTypeRegistry.serverboundPlay().registerLarge(CyclePackets.Cycle.TYPE,
			CyclePackets.Cycle.CODEC, CyclePackets.CYCLE_PAYLOAD_LIMIT);
		PayloadTypeRegistry.clientboundPlay().registerLarge(CyclePackets.Cycle.TYPE,
			CyclePackets.Cycle.CODEC, CyclePackets.CYCLE_PAYLOAD_LIMIT);
		PayloadTypeRegistry.serverboundPlay().register(CoWorldPackets.SubServerFailed.TYPE,
			CoWorldPackets.SubServerFailed.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(CoWorldPackets.Leaving.TYPE, CoWorldPackets.Leaving.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(CoWorldPackets.Left.TYPE, CoWorldPackets.Left.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(SimulationDistanceUpdate.TYPE,
			SimulationDistanceUpdate.CODEC);
		PayloadTypeRegistry.clientboundPlay().registerLarge(RedstonePackets.Band.TYPE,
			RedstonePackets.Band.CODEC, RedstonePackets.BAND_SUMMARY_LIMIT);
		PayloadTypeRegistry.serverboundPlay().registerLarge(RedstonePackets.Band.TYPE,
			RedstonePackets.Band.CODEC, RedstonePackets.BAND_SUMMARY_LIMIT);
		// The consolidation preparation pair: the source's prepared observation up, the destination's receipt back.
		// Both are bounded by their own member counts, so neither needs the band's byte limit.
		PayloadTypeRegistry.serverboundPlay().register(ConsolidationPackets.Prepared.TYPE,
			ConsolidationPackets.Prepared.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(ConsolidationPackets.Applied.TYPE,
			ConsolidationPackets.Applied.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(ConsolidationPackets.PrepareRequest.TYPE,
			ConsolidationPackets.PrepareRequest.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(ConsolidationPackets.Attempt.TYPE,
			ConsolidationPackets.Attempt.CODEC);
		PayloadTypeRegistry.clientboundPlay().registerLarge(GroupPackets.EntityGroupState.TYPE,
			GroupPackets.EntityGroupState.CODEC, GroupPackets.GROUP_PAYLOAD_LIMIT);
		PayloadTypeRegistry.serverboundPlay().register(GroupPackets.GroupInstalled.TYPE,
			GroupPackets.GroupInstalled.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(HandoverPackets.Offer.TYPE, HandoverPackets.Offer.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(HandoverPackets.Stop.TYPE, HandoverPackets.Stop.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(HandoverPackets.FinalMarker.TYPE,
			HandoverPackets.FinalMarker.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(HandoverPackets.Commit.TYPE, HandoverPackets.Commit.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(HandoverPackets.Abort.TYPE, HandoverPackets.Abort.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(HandoverPackets.Ready.TYPE, HandoverPackets.Ready.CODEC);
		// The intake room travels the loopback link only, from the child to its client; registering it in both
		// directions keeps one codec for the link frame rather than a second format for a status number.
		PayloadTypeRegistry.serverboundPlay().register(HandoverPackets.IntakeRoom.TYPE,
			HandoverPackets.IntakeRoom.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(HandoverPackets.IntakeRoom.TYPE,
			HandoverPackets.IntakeRoom.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(HandoverPackets.SnapshotRefused.TYPE,
			HandoverPackets.SnapshotRefused.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(HandoverPackets.SnapshotRefused.TYPE,
			HandoverPackets.SnapshotRefused.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(HandoverPackets.FinalMarker.TYPE,
			HandoverPackets.FinalMarker.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(HandoverPackets.Installed.TYPE, HandoverPackets.Installed.CODEC);
		// The install refusal travels the loopback link from the child to its client as a link frame, and the play
		// connection from that client to the real server, which is the only side that reads it. Registering it in the
		// serverbound direction is what a handler needs: without it the server refuses to start, because a receiver
		// with no registered payload type cannot be bound.
		PayloadTypeRegistry.serverboundPlay().register(HandoverPackets.InstallRefused.TYPE,
			HandoverPackets.InstallRefused.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(HandoverPackets.AbortApplied.TYPE,
			HandoverPackets.AbortApplied.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(HandoverShadowPackets.ShadowHashRequest.TYPE,
			HandoverShadowPackets.ShadowHashRequest.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(HandoverShadowPackets.ShadowHashReport.TYPE,
			HandoverShadowPackets.ShadowHashReport.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(HandoverShadowPackets.ShadowRecovery.TYPE,
			HandoverShadowPackets.ShadowRecovery.CODEC);
		NativeTailCapture.register();
		CoWorldLog.info("Common loading");
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}
}
