package io.github.vgamerv3.fastboot26.client.mixin.reload;

import io.github.vgamerv3.fastboot26.client.reload.Stage2PromotionController;
import io.github.vgamerv3.fastboot26.state.FastBootReloadStage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl;
import net.minecraft.client.multiplayer.ClientConfigurationPacketListenerImpl;
import net.minecraft.client.multiplayer.CommonListenerCookie;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.configuration.ClientboundFinishConfigurationPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Holds {@code ServerboundFinishConfigurationPacket} on vanilla servers that do
 * not push a resource pack until full Stage-2 world assets finish loading.
 */
@Mixin(value = ClientConfigurationPacketListenerImpl.class, priority = 900)
public abstract class ClientConfigurationBarrierMixin extends ClientCommonPacketListenerImpl {
	protected ClientConfigurationBarrierMixin(Minecraft minecraft, Connection connection, CommonListenerCookie cookie) {
		super(minecraft, connection, cookie);
	}

	@Inject(
		method = "handleConfigurationFinished",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/network/PacketProcessor;)V",
			shift = At.Shift.AFTER
		),
		cancellable = true
	)
	private void fastboot26$holdConfigurationFinishUntilStage2(
		ClientboundFinishConfigurationPacket packet,
		CallbackInfo ci
	) {
		if (FastBootReloadStage.isStage2Ready()) {
			return;
		}
		ci.cancel();
		Stage2PromotionController.ensureStage2(this.minecraft, "server configuration finish")
			.thenRunAsync(() -> {
				if (this.connection != null
					&& this.connection.isConnected()
					&& this.connection.getPacketListener() == (Object) this) {
					((ClientConfigurationPacketListenerImpl) (Object) this).handleConfigurationFinished(packet);
				}
			}, this.minecraft);
	}
}
