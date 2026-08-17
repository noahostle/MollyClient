package com.molly.client.command;

import com.molly.client.feature.BlinkController;
import com.molly.client.feature.RemoteViewController;
import com.molly.client.gui.MollyMenuScreen;
import com.molly.client.module.MollyModule;
import com.molly.client.module.ModuleManager;
import java.util.Arrays;
import java.util.Locale;
import net.minecraft.client.Minecraft;

public final class MollyCommandHandler {
	private MollyCommandHandler() {
	}

	public static void handle(final String rawMessage) {
		String[] args = rawMessage.trim().split("\\s+");
		if (args.length < 2 || args[1].equalsIgnoreCase("help")) {
			help();
			return;
		}

		switch (args[1].toLowerCase(Locale.ROOT)) {
			case "menu" -> Minecraft.getInstance().gui.setScreen(new MollyMenuScreen());
			case "toggle" -> toggle(args);
			case "on" -> set(args, true);
			case "off" -> set(args, false);
			case "list" -> listModules();
			case "tp" -> packetTeleport(args);
			case "view" -> remoteView(args);
			default -> ModuleManager.notify("Unknown command. Use /molly help.");
		}
	}

	private static void toggle(final String[] args) {
		MollyModule module = moduleArg(args);
		if (module != null) {
			ModuleManager.toggle(module);
		}
	}

	private static void set(final String[] args, final boolean enabled) {
		MollyModule module = moduleArg(args);
		if (module != null) {
			ModuleManager.setEnabled(module, enabled);
		}
	}

	private static MollyModule moduleArg(final String[] args) {
		if (args.length < 3) {
			ModuleManager.notify("Expected a module name.");
			return null;
		}
		MollyModule module = MollyModule.byName(args[2]);
		if (module == null) {
			ModuleManager.notify("Unknown module: " + args[2]);
		}
		return module;
	}

	private static void packetTeleport(final String[] args) {
		if (args.length != 5) {
			ModuleManager.notify("Usage: /molly tp <x> <y> <z>");
			return;
		}
		Minecraft client = Minecraft.getInstance();
		if (client.player == null) {
			ModuleManager.notify("Join a world before using packet TP.");
			return;
		}
		try {
			double x = resolveCoordinate(args[2], client.player.getX());
			double y = resolveCoordinate(args[3], client.player.getY());
			double z = resolveCoordinate(args[4], client.player.getZ());
			BlinkController.stageTeleport(x, y, z);
		} catch (NumberFormatException exception) {
			ModuleManager.notify("Coordinates must be finite numbers or relative values such as ~, ~5, or ~-2.5.");
		}
	}

	private static void remoteView(final String[] args) {
		if (MollyModule.REMOTE_VIEW.isEnabled()) {
			ModuleManager.setEnabled(MollyModule.REMOTE_VIEW, false);
			return;
		}

		if (args.length > 2) {
			String name = String.join(" ", Arrays.copyOfRange(args, 2, args.length));
			if (!RemoteViewController.selectNamedTarget(name)) {
				ModuleManager.notify("Entity \"" + name + "\" could not be found.");
				return;
			}
		}
		ModuleManager.setEnabled(MollyModule.REMOTE_VIEW, true);
	}

	private static double resolveCoordinate(final String value, final double origin) {
		if (!value.startsWith("~")) {
			return finiteCoordinate(value);
		}
		double offset = value.length() == 1 ? 0.0 : finiteCoordinate(value.substring(1));
		return requireFinite(origin + offset);
	}

	private static double finiteCoordinate(final String value) {
		return requireFinite(Double.parseDouble(value));
	}

	private static double requireFinite(final double coordinate) {
		if (!Double.isFinite(coordinate)) {
			throw new NumberFormatException("non-finite coordinate");
		}
		return coordinate;
	}

	private static void listModules() {
		String states = Arrays.stream(MollyModule.values())
			.map(module -> module.id() + "=" + (module.isEnabled() ? "on" : "off"))
			.reduce((left, right) -> left + ", " + right)
			.orElse("none");
		ModuleManager.notify(states);
	}

	private static void help() {
		ModuleManager.notify("/molly menu | list | toggle <module> | on/off <module> | tp <x> <y> <z> | view [entity]");
		ModuleManager.notify("TP coordinates accept ~, ~<offset>, and absolute values on each axis.");
		ModuleManager.notify("Remote View follows the nearest living entity, or an exact entity name when supplied.");
		ModuleManager.notify("Packet TP freezes your view while it queues a segmented path, then releases automatically.");
	}
}
