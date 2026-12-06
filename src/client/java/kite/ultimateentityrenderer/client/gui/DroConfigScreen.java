package kite.ultimateentityrenderer.client.gui;

//? if >=1.21 {

import com.mojang.serialization.Codec;
import kite.ultimateentityrenderer.client.DroConfig;
import kite.ultimateentityrenderer.client.instancing.DisplayInstancing;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * The on/off switches and the animated-texture policy, opened from Mod Menu. Changes apply at once
 * (the hot path reads the config every time) and are written to the JSON when the screen closes.
 * Counts and distances stay in the JSON file: a slider for each would be a lot of screen for values
 * nobody retunes.
 */
public final class DroConfigScreen extends OptionsSubScreen {
	private static final String KEY = "kfc-ultimate-entity-renderer.config.";

	/** Set when something changed, so closing the screen only saves and rebuilds when it has to. */
	private boolean dirty;

	public DroConfigScreen(Screen lastScreen) {
		super(lastScreen, Minecraft.getInstance().options, Component.translatable(KEY + "title"));
	}

	@Override
	protected void addOptions() {
		DroConfig cfg = DroConfig.get();
		DroConfig.Instancing inst = cfg.instancing;

		list.addBig(bool("enabled", cfg.enabled, v -> cfg.enabled = v));
		list.addSmall(
				bool("instancing", inst.enabled, v -> inst.enabled = v),
				bool("culling", cfg.culling.enabled, v -> cfg.culling.enabled = v));
		list.addSmall(
				bool("blockDisplays", inst.blockDisplays, v -> inst.blockDisplays = v),
				bool("itemDisplays", inst.itemDisplays, v -> inst.itemDisplays = v));
		list.addSmall(
				bool("textDisplays", inst.textDisplays, v -> inst.textDisplays = v),
				bool("itemEntities", inst.itemEntities, v -> inst.itemEntities = v));
		list.addSmall(
				bool("placedEntities", inst.placedEntities, v -> inst.placedEntities = v),
				bool("fabricMeshes", inst.fabricMeshes, v -> inst.fabricMeshes = v));
		list.addSmall(
				bool("untexturedLayers", inst.untexturedLayers, v -> inst.untexturedLayers = v),
				bool("defaultFontOnly", inst.defaultFontOnly, v -> inst.defaultFontOnly = v));
		list.addSmall(
				bool("light", cfg.light.enabled, v -> cfg.light.enabled = v),
				bool("hudLines", cfg.debug.hudLines, v -> cfg.debug.hudLines = v));
		list.addSmall(
				bool("entityModels", inst.entityModels, v -> inst.entityModels = v),
				bool("heldItems", inst.heldItems, v -> inst.heldItems = v));
		list.addBig(bool("translucentTextures", inst.translucentTextures, v -> inst.translucentTextures = v));
		list.addBig(bool("shaderPacks", inst.shaderPacks, v -> inst.shaderPacks = v));
		list.addBig(bool("staticDisplays", inst.staticDisplays, v -> inst.staticDisplays = v));
		list.addBig(animatedTextures(cfg));
		list.addSmall(
				bool("profile", cfg.debug.profile, v -> cfg.debug.profile = v),
				bool("logRenderLayers", cfg.debug.logRenderLayers, v -> cfg.debug.logRenderLayers = v));
		list.addBig(bool("logNotInstanced", cfg.debug.logNotInstanced, v -> cfg.debug.logNotInstanced = v));
	}

	private OptionInstance<Boolean> bool(String id, boolean value, Consumer<Boolean> setter) {
		String key = KEY + id;
		return OptionInstance.createBoolean(
				key,
				OptionInstance.cachedConstantTooltip(Component.translatable(key + ".tooltip")),
				value,
				v -> {
					setter.accept(v);
					dirty = true;
				});
	}

	private OptionInstance<DroConfig.AnimatedTexturePolicy> animatedTextures(DroConfig cfg) {
		String key = KEY + "animatedTextures";
		return new OptionInstance<>(
				key,
				OptionInstance.cachedConstantTooltip(Component.translatable(key + ".tooltip")),
				// The button puts the name in front of this by itself.
				(caption, value) -> Component.translatable(key + "." + value.name().toLowerCase(Locale.ROOT)),
				new OptionInstance.Enum<>(
						List.of(DroConfig.AnimatedTexturePolicy.values()),
						Codec.STRING.xmap(DroConfig.AnimatedTexturePolicy::valueOf, DroConfig.AnimatedTexturePolicy::name)),
				cfg.animatedTextures,
				v -> {
					cfg.animatedTextures = v;
					dirty = true;
				});
	}

	@Override
	public void removed() {
		super.removed();
		if (!dirty) return;
		DroConfig.get().save();
		// Already-built meshes were decided under the old settings; drop them so they are rebuilt.
		DisplayInstancing.invalidate();
		dirty = false;
	}
}
//?}
