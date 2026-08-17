package com.molly.client.mixin;

import com.molly.client.command.MollyCommandHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChatScreen.class)
public abstract class ChatHook {
	@Inject(method = "handleChatInput", at = @At("HEAD"), cancellable = true)
	private void molly$handleClientCommand(final String message, final boolean addToRecent, final CallbackInfo ci) {
		String normalized = message.trim().toLowerCase();
		if (!normalized.equals("/molly") && !normalized.startsWith("/molly ")) {
			return;
		}
		if (addToRecent) {
			Minecraft.getInstance().gui.hud.getChat().addRecentChat(message);
		}
		MollyCommandHandler.handle(message);
		ci.cancel();
	}
}
