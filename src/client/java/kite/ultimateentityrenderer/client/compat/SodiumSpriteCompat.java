package kite.ultimateentityrenderer.client.compat;

//? if >=1.21 {

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

/**
 * Bridge to Sodium's "this sprite is in use" signal.
 *
 * <p>Vanilla {@code SpriteAtlasTexture#tickAnimatedSprites} advances every animated sprite
 * unconditionally, so animated textures work no matter how geometry reaches the screen. Sodium
 * replaces that with on-demand animation: a sprite only advances if something marked it active
 * during the frame, and the marking happens while the normal render path reads the baked quads.
 *
 * <p>A cached mesh never touches a {@code BakedQuad} or a {@code TextureAtlasSprite}, so with Sodium installed
 * the sprites of a cached block display would go stale and the texture would freeze on one frame.
 * Sodium exposes {@code SpriteUtil} precisely so that mods bypassing the normal path can keep the
 * animation alive - Flywheel/Vanillin use it the same way in their {@code SodiumCompat}.
 *
 * <p>Bound reflectively so the mod neither depends on nor is built against Sodium. Both API shapes
 * are handled: the older static {@code SpriteUtil.markSpriteActive(sprite)} and the newer
 * {@code SpriteUtil.INSTANCE.markSpriteActive(sprite)}.
 */
public final class SodiumSpriteCompat {
	private static final Logger LOGGER = LoggerFactory.getLogger("kfc-ultimate-entity-renderer/sodium");
	private static final String SPRITE_UTIL = "net.caffeinemc.mods.sodium.api.texture.SpriteUtil";

	/** {@code (TextureAtlasSprite)void}, already bound to the singleton when the API is instance based. */
	private static final MethodHandle MARK_SPRITE_ACTIVE;
	private static final boolean SODIUM_PRESENT;

	static {
		SODIUM_PRESENT = FabricLoader.getInstance().isModLoaded("sodium");
		MARK_SPRITE_ACTIVE = SODIUM_PRESENT ? resolve() : null;

		if (SODIUM_PRESENT && MARK_SPRITE_ACTIVE == null) {
			LOGGER.warn(
					"Sodium is installed but {} could not be bound. Block states with animated textures "
							+ "will bypass the geometry cache so their animation keeps running.",
					SPRITE_UTIL);
		}
	}

	private SodiumSpriteCompat() {
	}

	private static MethodHandle resolve() {
		try {
			Class<?> spriteUtil = Class.forName(SPRITE_UTIL);
			MethodHandles.Lookup lookup = MethodHandles.lookup();
			MethodType signature = MethodType.methodType(void.class, TextureAtlasSprite.class);

			try {
				// Newer Sodium: an interface with a singleton in a static INSTANCE field.
				Object instance = spriteUtil.getField("INSTANCE").get(null);
				return lookup.findVirtual(spriteUtil, "markSpriteActive", signature).bindTo(instance);
			} catch (NoSuchFieldException | IllegalAccessException | NoSuchMethodException ignored) {
				// Older Sodium: a utility class with a static method.
				return lookup.findStatic(spriteUtil, "markSpriteActive", signature);
			}
		} catch (Throwable t) {
			return null;
		}
	}

	/** True when animated sprites need an explicit signal and we are able to give it. */
	public static boolean canMarkSprites() {
		return MARK_SPRITE_ACTIVE != null;
	}

	/**
	 * True when something on this instance gates sprite animation behind usage, but we have no way
	 * to signal it. Callers should then avoid caching geometry that uses animated sprites.
	 */
	public static boolean needsFallback() {
		return SODIUM_PRESENT && MARK_SPRITE_ACTIVE == null;
	}

	public static void markActive(TextureAtlasSprite sprite) {
		MethodHandle handle = MARK_SPRITE_ACTIVE;
		if (handle == null) return;

		try {
			handle.invokeExact(sprite);
		} catch (Throwable ignored) {
			// A broken bridge must never take the render thread down.
		}
	}
}
//?}
