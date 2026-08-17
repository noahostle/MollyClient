package com.molly.client;

import com.molly.client.module.ModuleManager;
import net.fabricmc.api.ClientModInitializer;

public class MollyClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		ModuleManager.initialize();
	}
}
