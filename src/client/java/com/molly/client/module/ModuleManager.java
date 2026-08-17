package com.molly.client.module;

import com.mojang.blaze3d.platform.InputConstants;
import com.molly.Molly;
import com.molly.client.feature.BlinkController;
import com.molly.client.feature.EspController;
import com.molly.client.feature.FlightController;
import com.molly.client.feature.FastBreakController;
import com.molly.client.feature.FreecamController;
import com.molly.client.feature.PacketTeleportController;
import com.molly.client.feature.RemoteViewController;
import com.molly.client.feature.ScaffoldController;
import com.molly.client.feature.SpeedController;
import com.molly.client.feature.TrajectoriesController;
import com.molly.client.feature.XrayController;
import com.molly.client.gui.MollyMenuScreen;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

public final class ModuleManager {
	private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(Molly.id("molly"));
	private static KeyMapping menuKey;
	private static KeyMapping flightSpeedUpKey;
	private static KeyMapping flightSpeedDownKey;
	private static boolean initialized;

	private ModuleManager() {
	}

	public static void initialize() {
		if (initialized) {
			return;
		}

		initialized = true;
		menuKey = KeyMappingHelper.registerKeyMapping(
			new KeyMapping("key.molly.menu", InputConstants.Type.KEYSYM, InputConstants.KEY_RSHIFT, CATEGORY)
		);
		flightSpeedUpKey = KeyMappingHelper.registerKeyMapping(
			new KeyMapping("key.molly.flight_speed_up", InputConstants.Type.KEYSYM, InputConstants.KEY_EQUALS, CATEGORY)
		);
		flightSpeedDownKey = KeyMappingHelper.registerKeyMapping(
			new KeyMapping("key.molly.flight_speed_down", InputConstants.Type.KEYSYM, InputConstants.KEY_MINUS, CATEGORY)
		);
		for (MollyModule module : MollyModule.values()) {
			module.registerKey(CATEGORY);
		}

		EspController.initialize();
		FastBreakController.initialize();
		TrajectoriesController.initialize();
		ClientTickEvents.END_CLIENT_TICK.register(ModuleManager::onEndTick);
	}

	private static void onEndTick(final Minecraft client) {
		RemoteViewController.tick(client);
		FreecamController.tickCamera(client);
		EspController.tick(client);
		PacketTeleportController.tick(client);
		SpeedController.tickInventoryWalk(client);
		while (menuKey.consumeClick()) {
			if (client.gui.screen() instanceof MollyMenuScreen) {
				client.gui.setScreen(null);
			} else if (client.gui.screen() == null) {
				client.gui.setScreen(new MollyMenuScreen());
			}
		}

		if (client.gui.screen() != null) {
			return;
		}
		while (flightSpeedUpKey.consumeClick()) {
			FlightController.adjustSpeed(1);
		}
		while (flightSpeedDownKey.consumeClick()) {
			FlightController.adjustSpeed(-1);
		}

		for (MollyModule module : MollyModule.values()) {
			while (module.keyMapping().consumeClick()) {
				toggle(module);
			}
		}
	}

	public static void toggle(final MollyModule module) {
		setEnabled(module, !module.isEnabled());
	}

	public static void setEnabled(final MollyModule module, final boolean enabled) {
		if (module == null || module.isEnabled() == enabled) {
			return;
		}
		if (enabled && module == MollyModule.REMOTE_VIEW && !RemoteViewController.prepareEnable()) {
			return;
		}

		if (enabled && module == MollyModule.FREECAM) {
			setEnabled(MollyModule.FLIGHT, false);
			setEnabled(MollyModule.BLINK, false);
			setEnabled(MollyModule.REMOTE_VIEW, false);
		} else if (enabled && module == MollyModule.FLIGHT) {
			setEnabled(MollyModule.FREECAM, false);
			setEnabled(MollyModule.REMOTE_VIEW, false);
		} else if (enabled && module == MollyModule.BLINK) {
			setEnabled(MollyModule.FREECAM, false);
		} else if (enabled && module == MollyModule.REMOTE_VIEW) {
			setEnabled(MollyModule.FREECAM, false);
			setEnabled(MollyModule.FLIGHT, false);
		} else if (enabled && module == MollyModule.ANTI_HUNGER) {
			setEnabled(MollyModule.ANTI_FALL, false);
		} else if (enabled && module == MollyModule.ANTI_FALL) {
			setEnabled(MollyModule.ANTI_HUNGER, false);
		}

		module.setEnabled(enabled);
		switch (module) {
			case FREECAM -> FreecamController.onToggle(enabled);
			case REMOTE_VIEW -> RemoteViewController.onToggle(enabled);
			case FLIGHT -> FlightController.onToggle(enabled);
			case XRAY -> XrayController.refreshChunks();
			case BLINK -> BlinkController.onToggle(enabled);
			case FAST_BREAK -> {
				if (!enabled) {
					FastBreakController.clear();
				}
			}
			case SCAFFOLD -> {
				if (!enabled) {
					ScaffoldController.reset();
				}
			}
			default -> {
			}
		}

		notify(module.displayName() + " " + (enabled ? "enabled" : "disabled"));
	}

	public static KeyMapping menuKey() {
		return menuKey;
	}

	public static void notify(final String message) {
		Minecraft client = Minecraft.getInstance();
		if (client.player != null) {
			client.gui.hud.getChat().addClientSystemMessage(Component.literal("[Molly] " + message));
		}
	}
}
