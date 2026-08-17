package com.molly.client.feature;

import net.minecraft.client.Minecraft;

public final class XrayController {
	private XrayController() {
	}

	public static void refreshChunks() {
		Minecraft client = Minecraft.getInstance();
		if (client.level != null) {
			client.levelExtractor.allChanged();
		}
	}
}
