package com.molly.client.mixin;

import io.netty.channel.ChannelFutureListener;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Exposes Connection's event-loop-safe immediate packet path. */
@Mixin(Connection.class)
public interface ClientConnectionInvoker {
	@Invoker("sendPacket")
	void molly$sendImmediately(Packet<?> packet, ChannelFutureListener listener, boolean flush);
}
