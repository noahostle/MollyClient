package com.molly.client.gui;

import com.mojang.blaze3d.platform.InputConstants;
import com.molly.client.feature.FlightController;
import com.molly.client.module.MollyModule;
import com.molly.client.module.ModuleManager;
import java.util.Locale;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

public final class MollyMenuScreen extends Screen {
	private MollyModule listeningFor;

	public MollyMenuScreen() {
		super(Component.literal("Molly Client"));
	}

	@Override
	protected void init() {
		super.init();
		MollyModule[] modules = MollyModule.values();
		int availableRows = Math.max(1, (this.height - 82) / 22);
		int columns = modules.length > availableRows ? 2 : 1;
		int rows = (modules.length + columns - 1) / columns;
		int columnGap = 6;
		int totalWidth = Math.min(columns == 1 ? 280 : 560, this.width - 20);
		int columnWidth = (totalWidth - columnGap * (columns - 1)) / columns;
		int bindWidth = Math.min(100, Math.max(62, columnWidth / 3));
		int toggleWidth = columnWidth - bindWidth - 4;
		int left = (this.width - totalWidth) / 2;

		for (int index = 0; index < modules.length; index++) {
			MollyModule module = modules[index];
			int column = index / rows;
			int row = index % rows;
			int x = left + column * (columnWidth + columnGap);
			int y = 30 + row * 22;
			this.addRenderableWidget(
				Button.builder(toggleLabel(module), button -> {
					ModuleManager.toggle(module);
					button.setMessage(toggleLabel(module));
				}).bounds(x, y, toggleWidth, 20).build()
			);
			this.addRenderableWidget(
				Button.builder(bindLabel(module), button -> {
					this.listeningFor = module;
					this.rebuildWidgets();
				}).bounds(x + toggleWidth + 4, y, bindWidth, 20).build()
			);
		}

		int speedTotalWidth = Math.min(280, totalWidth);
		int speedLeft = (this.width - speedTotalWidth) / 2;
		int speedY = 34 + rows * 22;
		int speedButtonWidth = (speedTotalWidth - 4) / 2;
		this.addRenderableWidget(
			Button.builder(Component.literal("Flight speed −"), button -> {
				FlightController.adjustSpeed(-1);
				this.rebuildWidgets();
			}).bounds(speedLeft, speedY, speedButtonWidth, 20).build()
		);
		this.addRenderableWidget(
			Button.builder(Component.literal("Flight speed +"), button -> {
				FlightController.adjustSpeed(1);
				this.rebuildWidgets();
			}).bounds(speedLeft + speedButtonWidth + 4, speedY, speedButtonWidth, 20).build()
		);
	}

	@Override
	public void extractRenderState(final GuiGraphicsExtractor graphics, final int mouseX, final int mouseY, final float partialTick) {
		super.extractRenderState(graphics, mouseX, mouseY, partialTick);
		graphics.centeredText(this.font, this.title, this.width / 2, 10, 0xFFFFFFFF);
		String footer = this.listeningFor == null
			? String.format(Locale.ROOT, "Flight/freecam %.1f • - / = adjust • /molly help", FlightController.movementSpeed())
			: "Press a key for " + this.listeningFor.displayName() + " (Esc clears it)";
		graphics.centeredText(this.font, footer, this.width / 2, this.height - 14, 0xFFAAAAAA);
	}

	@Override
	public boolean keyPressed(final KeyEvent event) {
		if (this.listeningFor != null) {
			KeyMapping mapping = this.listeningFor.keyMapping();
			mapping.setKey(event.isEscape() ? InputConstants.UNKNOWN : InputConstants.getKey(event));
			KeyMapping.resetMapping();
			this.minecraft.options.save();
			this.listeningFor = null;
			this.rebuildWidgets();
			return true;
		}
		if (ModuleManager.menuKey().matches(event)) {
			this.onClose();
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	private Component toggleLabel(final MollyModule module) {
		return Component.literal(module.displayName() + ": " + (module.isEnabled() ? "ON" : "OFF"));
	}

	private Component bindLabel(final MollyModule module) {
		if (this.listeningFor == module) {
			return Component.literal("Press key…");
		}
		return Component.literal("Key: ").append(module.keyMapping().getTranslatedKeyMessage());
	}
}
