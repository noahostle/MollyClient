package com.molly.client.module;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;

public enum MollyModule {
	ESP("esp", "ESP", "Draws player boxes and tracers plus loaded chest, ender chest and shulker highlights.", InputConstants.KEY_G),
	TRAJECTORIES("trajectories", "Trajectories", "Predicts throwable paths and marks block, entity and miss endpoints.", InputConstants.KEY_C),
	REACH("reach", "Reach", "Reliable 14-block targeting with one hidden approach and return.", InputConstants.KEY_R),
	ARROW_DAMAGE("arrowdamage", "Arrow Damage", "Amplifies bow velocity by spoofing movement immediately before release.", InputConstants.KEY_Z),
	CRITICALS("criticals", "Criticals", "Spoofs a packet jump immediately before grounded living-entity attacks.", InputConstants.KEY_Y),
	MACE_DAMAGE("macedamage", "Mace Damage", "Spoofs maximum accepted fall distance immediately before mace attacks.", InputConstants.KEY_SEMICOLON),
	FREECAM("freecam", "Freecam", "Moves only the camera while the local player remains in place.", InputConstants.KEY_U),
	XRAY("xray", "X-Ray", "Rebuilds chunks showing ores, ancient debris and block entities.", InputConstants.KEY_X),
	FULL_BRIGHT("fullbright", "Full Bright", "Forces a white, maximum-brightness lightmap without potion effects.", InputConstants.KEY_H),
	FLIGHT("flight", "Flight", "Client flight with adjustable speed, vertical controls and no local gravity.", InputConstants.KEY_F),
	SPEED("speed", "Speed Suite", "Fast movement, no-slow, high jump, inventory walk, packet step and local safe-fall.", InputConstants.KEY_V),
	SCAFFOLD("scaffold", "Scaffold", "Places selected hotbar blocks beneath the player.", InputConstants.KEY_B),
	BLINK("blink", "Blink", "Queues movement packets and releases them when disabled.", InputConstants.KEY_P),
	ANTI_HUNGER("antihunger", "Anti Hunger", "Spoofs safe grounded movement as airborne to reduce movement exhaustion.", InputConstants.KEY_N),
	FAST_BREAK("fastbreak", "Fast Break", "Removes the mining delay and sends early, sequence-aware finish attempts.", InputConstants.KEY_M),
	REMOTE_VIEW("remoteview", "Remote View", "Views a nearby living entity while your real player and model stay put.", InputConstants.KEY_O),
	ANTI_FALL("antifall", "Anti Fall", "Spoofs periodic landings to prevent accumulated server fall distance.", InputConstants.KEY_J),
	ANTI_KNOCKBACK("antiknockback", "Anti Knockback", "Ignores server velocity and explosion knockback applied to you.", InputConstants.KEY_K);

	private final String id;
	private final String displayName;
	private final String description;
	private final int defaultKey;
	private volatile boolean enabled;
	private KeyMapping keyMapping;

	MollyModule(final String id, final String displayName, final String description, final int defaultKey) {
		this.id = id;
		this.displayName = displayName;
		this.description = description;
		this.defaultKey = defaultKey;
	}

	void registerKey(final KeyMapping.Category category) {
		this.keyMapping = KeyMappingHelper.registerKeyMapping(
			new KeyMapping("key.molly." + this.id, InputConstants.Type.KEYSYM, this.defaultKey, category)
		);
	}

	public String id() {
		return this.id;
	}

	public String displayName() {
		return this.displayName;
	}

	public String description() {
		return this.description;
	}

	public boolean isEnabled() {
		return this.enabled;
	}

	void setEnabled(final boolean enabled) {
		this.enabled = enabled;
	}

	public KeyMapping keyMapping() {
		return this.keyMapping;
	}

	public static MollyModule byName(final String name) {
		String normalized = name.toLowerCase().replace("-", "").replace("_", "").replace(" ", "");
		for (MollyModule module : values()) {
			String id = module.id.replace("-", "").replace("_", "");
			String display = module.displayName.toLowerCase().replace(" ", "");
			if (id.equals(normalized) || display.equals(normalized)) {
				return module;
			}
		}
		return null;
	}
}
