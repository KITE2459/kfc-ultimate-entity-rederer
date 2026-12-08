package kite.ultimateentityrenderer.client;

import net.fabricmc.api.ClientModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
//? if >=1.21 {
import kite.ultimateentityrenderer.client.compat.SodiumSpriteCompat;
import kite.ultimateentityrenderer.client.instancing.DisplayInstancing;
import kite.ultimateentityrenderer.client.light.DisplayLightCache;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
//? if >=26.1 {
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
//?} else if >=1.21.10 {
/*import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
*///?} else if >=1.21.9 {
/*import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
*///?} else {
/*import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
*///?}
//? if >=1.21.9 {
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
//?} else {
/*import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.server.packs.resources.ResourceManager;
*///?}
//? if >=1.21.9 {
import net.minecraft.client.gui.components.debug.DebugScreenEntries;
//?}
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.server.packs.PackType;
//? if >=1.21.11 {
import net.minecraft.resources.Identifier;
//?} else {
/*import net.minecraft.resources.ResourceLocation;
*///?}
//?}

/**
 * Client entrypoint. Everything this mod does lives in mixins on the display entity render path;
 * this class only loads the config and wires up cache invalidation.
 */
public class KfcUltimateEntityRendererClient implements ClientModInitializer {
	public static final String MOD_ID = "kfc-ultimate-entity-renderer";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitializeClient() {
		//? if >=1.21 {
		DroConfig config = DroConfig.load();

		// Baked models are rebuilt on every resource reload, so the captured geometry has to go.
		//? if >=1.21.9 {
		//? if >=26.1 {
		ResourceLoader.get(PackType.CLIENT_RESOURCES).registerReloadListener(
		//?} else {
		/*ResourceLoader.get(PackType.CLIENT_RESOURCES).registerReloader(
		*///?}
				//? if >=1.21.11 {
				Identifier.fromNamespaceAndPath(MOD_ID, "cache_invalidation"),
				//?} else {
				/*ResourceLocation.fromNamespaceAndPath(MOD_ID, "cache_invalidation"),
				*///?}
				(ResourceManagerReloadListener) manager -> {
					DisplayLightCache.clear();
					// Uploaded meshes point at atlas sprites and render layers from the pack
					// that just went away.
					DisplayInstancing.invalidate();
				});
		//?} else {
		/*ResourceManagerHelper.get(PackType.CLIENT_RESOURCES).registerReloadListener(new SimpleSynchronousResourceReloadListener() {
			@Override
			public ResourceLocation getFabricId() {
				return ResourceLocation.fromNamespaceAndPath(MOD_ID, "cache_invalidation");
			}

			@Override
			public void onResourceManagerReload(ResourceManager manager) {
				DisplayLightCache.clear();
				DisplayInstancing.invalidate();
			}
		});
		*///?}

		// The leading underscore sorts this namespace ahead of the others. F3 lays groups out in entry id
		// order and puts the first half in the left column, so this is what keeps the block on the left.
		//? if >=26.4 {
		/*net.minecraft.core.Registry.register(net.minecraft.client.core.registries.BuiltInClientRegistries.DEBUG_SCREEN_ENTRY,
				Identifier.fromNamespaceAndPath("_" + MOD_ID, "stats"), new DroDebugEntry());
		*///?} else if >=1.21.11 {
		DebugScreenEntries.register(Identifier.fromNamespaceAndPath("_" + MOD_ID, "stats"), new DroDebugEntry());
		//?} else if >=1.21.9 {
		/*DebugScreenEntries.register(ResourceLocation.fromNamespaceAndPath("_" + MOD_ID, "stats"), new DroDebugEntry());
		*///?}

		DisplayInstancing.init();

		ClientTickEvents.END_CLIENT_TICK.register(client -> DroStats.rollTick());

		// Registered here rather than inside the instancing hooks so the counters keep reporting even
		// while a shader pack has instancing suspended.
		//? if >=26.1 {
		LevelRenderEvents.END_MAIN.register(context -> {
		//?} else if >=1.21.10 {
		/*WorldRenderEvents.END_MAIN.register(context -> {
		*///?} else if >=1.21.9 {
		/*// 1.21.9 has no world render events; the HUD callback runs once per frame as well.
		HudRenderCallback.EVENT.register((graphics, tickCounter) -> {
		*///?} else {
		/*WorldRenderEvents.END.register(context -> {
		*///?}
			DroStats.rollFrame();
			DroProfiler.setEnabled(DroConfig.get().debug.profile);
			DroProfiler.rollFrame();
		});

		if (config.debug.logOnStartup) {
			LOGGER.info(
					"display render optimisations - frustum culling: {}, instancing: {}, light cache: {}",
					config.cullingActive(), config.instancingActive(), config.lightCacheActive());
			LOGGER.info(
					"animated texture policy: {} (sodium sprite bridge: {})",
					config.animatedTextures,
					SodiumSpriteCompat.canMarkSprites()
							? "bound"
							: (SodiumSpriteCompat.needsFallback() ? "unavailable - animated blocks bypass the cache" : "not needed"));
		}
		//?} else {
		/*// This version has culling and the light memo only; both live in mixins, so there is nothing to wire.
		DroConfig config = DroConfig.load();
		if (config.debug.logOnStartup) {
			LOGGER.info(
					"display render optimisations (culling and light memo on this Minecraft version) - frustum culling: {}, light cache: {}",
					config.cullingActive(), config.lightCacheActive());
		}
		*///?}
	}

}
