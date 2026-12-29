package gladiatorsarius.coworld.server.playerborder;

import com.mojang.serialization.DataResult;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;

import java.util.Objects;

/**
 * A real player as {@link PlayerStateInstall} sees it: the state the format carries, read and written whole.
 *
 * <p>{@code docs/player-border-handover.md} line 17 names what that state is - "the player's own saved data ... plus
 * what that data omits and a transfer needs: at least the cursor stack and the velocity". So this reads exactly those
 * three things and writes exactly those three things:
 *
 * <ul>
 * <li>the saved data is vanilla's own {@code saveWithoutId} output, and loading it is vanilla's own {@code load}, so
 * the format never has to describe an inventory, an experience total or an ender chest itself;</li>
 * <li>the cursor stack is the menu's carried stack, which vanilla's player save does not carry;</li>
 * <li>the velocity is the entity's delta movement, which the save carries only as motion and which the format states
 * explicitly for that reason.</li>
 * </ul>
 *
 * <p>Reading is the inverse of writing, so a rollback restores what was really there. Anything that cannot be encoded
 * or decoded throws rather than producing a partial state: a carried stack that does not survive a round trip is not
 * a stack this class will silently drop.
 *
 * <p>Server thread only, and it moves nobody: applying a state is a write to the player this target was built for.
 */
public final class ServerPlayerTarget implements PlayerStateInstall.Target {
	private final ServerPlayer player;

	public ServerPlayerTarget(ServerPlayer player) {
		this.player = Objects.requireNonNull(player, "player");
	}

	@Override
	public PlayerStateRead.State state() {
		HolderLookup.Provider registries = player.level().registryAccess();
		var out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registries);
		player.saveWithoutId(out);
		var velocity = player.getDeltaMovement();
		return new PlayerStateRead.State(out.buildResult(), stack(registries, player.containerMenu.getCarried()),
			velocity.x, velocity.y, velocity.z);
	}

	@Override
	public void restore(PlayerStateRead.State state) {
		Objects.requireNonNull(state, "state");
		HolderLookup.Provider registries = player.level().registryAccess();
		player.load(TagValueInput.create(ProblemReporter.DISCARDING, registries, state.savedData()));
		player.containerMenu.setCarried(item(registries, state.cursorStack()));
		player.setDeltaMovement(state.velocityX(), state.velocityY(), state.velocityZ());
	}

	/** The carried stack as the format carries it: an empty stack is an empty compound, not a missing field. */
	private static CompoundTag stack(HolderLookup.Provider registries, ItemStack carried) {
		if (carried.isEmpty()) return new CompoundTag();
		DataResult<Tag> encoded = ItemStack.CODEC.encodeStart(RegistryOps.create(NbtOps.INSTANCE, registries),
			carried);
		Tag tag = encoded.result().orElseThrow(() -> new IllegalArgumentException(
			"the carried stack cannot be encoded: " + encoded.error().map(DataResult.Error::message).orElse("")));
		if (!(tag instanceof CompoundTag compound)) {
			throw new IllegalArgumentException("the carried stack did not encode as a compound");
		}
		return compound;
	}

	/** The stack a transfer carries, decoded whole: a stack that does not read refuses rather than becoming empty. */
	private static ItemStack item(HolderLookup.Provider registries, CompoundTag tag) {
		if (tag.isEmpty()) return ItemStack.EMPTY;
		DataResult<ItemStack> decoded = ItemStack.CODEC.parse(RegistryOps.create(NbtOps.INSTANCE, registries), tag);
		return decoded.result().orElseThrow(() -> new IllegalArgumentException(
			"the carried stack cannot be decoded: " + decoded.error().map(DataResult.Error::message).orElse("")));
	}
}
