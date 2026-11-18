package kite.ultimateentityrenderer.client.compat;

//? if >=1.21 {

import net.fabricmc.loader.api.FabricLoader;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

/**
 * Asks Iris whether a shader pack is actually loaded.
 *
 * <p>Instanced geometry is drawn with our own program, which a shader pack cannot see, so it would
 * be missing from shadow and deferred passes. That only matters while a pack is in use - having
 * Iris installed with shaders switched off is no reason to give up instancing, and packs can be
 * toggled mid-session, so this is polled per frame rather than decided at startup.
 *
 * <p>Bound reflectively; the mod neither depends on nor is built against Iris.
 */
public final class IrisCompat {
	private static final MethodHandle IS_SHADER_PACK_IN_USE;

	static {
		IS_SHADER_PACK_IN_USE = resolve();
	}

	private IrisCompat() {
	}

	private static MethodHandle resolve() {
		if (!FabricLoader.getInstance().isModLoaded("iris")
				&& !FabricLoader.getInstance().isModLoaded("oculus")) {
			return null;
		}

		for (String className : new String[]{
				"net.irisshaders.iris.api.v0.IrisApi",
				"net.coderbot.iris.api.v0.IrisApi"}) {
			try {
				Class<?> irisApi = Class.forName(className);
				MethodHandles.Lookup lookup = MethodHandles.lookup();

				Object instance = lookup
						.findStatic(irisApi, "getInstance", MethodType.methodType(irisApi))
						.invoke();

				return lookup
						.findVirtual(irisApi, "isShaderPackInUse", MethodType.methodType(boolean.class))
						.bindTo(instance);
			} catch (Throwable ignored) {
				// Try the next candidate.
			}
		}

		// Iris is present but its API did not resolve. Assume a pack may be active so we never
		// silently break somebody's shaders.
		return null;
	}

	/** True when instanced drawing would be invisible to the active shader pass. */
	public static boolean isShaderPackInUse() {
		MethodHandle handle = IS_SHADER_PACK_IN_USE;
		if (handle == null) {
			return irisPresent();
		}

		try {
			return (boolean) handle.invokeExact();
		} catch (Throwable ignored) {
			return true;
		}
	}

	private static boolean irisPresent() {
		return FabricLoader.getInstance().isModLoaded("iris")
				|| FabricLoader.getInstance().isModLoaded("oculus");
	}
}
//?}
