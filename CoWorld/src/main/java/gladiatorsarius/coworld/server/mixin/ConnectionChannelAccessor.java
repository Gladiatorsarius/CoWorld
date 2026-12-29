package gladiatorsarius.coworld.server.mixin;

import io.netty.channel.Channel;
import net.minecraft.network.Connection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * The channel a connection writes to, which vanilla keeps private.
 *
 * <p>A simulated player needs a connection it can be ticked with and that goes nowhere: {@code ServerPlayer.tick}
 * dereferences it on its first line, and the level's chunk tracking sends to it as soon as anything is added in a chunk
 * the player watches. The only way to give it one is to hand its connection a channel, and the field is private, so this
 * is the one accessor that makes it possible.
 */
@Mixin(Connection.class)
public interface ConnectionChannelAccessor {
	@Accessor("channel")
	void coworld$setChannel(Channel channel);
}
