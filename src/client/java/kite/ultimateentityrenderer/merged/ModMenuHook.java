package kite.ultimateentityrenderer.merged;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;

/**
 * The Mod Menu entrypoint on every version, as a field so it can be decided at run time.
 *
 * <p>Only some builds have a settings screen. The entrypoint in fabric.mod.json cannot depend on the
 * version, so it always points here: {@link #API} is the running build's own Mod Menu class when it has
 * one, and otherwise an object that implements Mod Menu's interface with nothing but its defaults, which
 * means "no settings screen". This class is only loaded when Mod Menu asks for the entrypoint, so Mod
 * Menu's classes are known to exist by then; they are reached by name because the builds without a
 * screen are not compiled against Mod Menu at all.
 */
public final class ModMenuHook {
	public static final Object API = create();

	private ModMenuHook() {
	}

	private static Object create() {
		try {
			return Class.forName(Variants.className("client.gui.DroModMenu")).getDeclaredConstructor().newInstance();
		} catch (ClassNotFoundException noScreenInThisBuild) {
			return defaults();
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	private static Object defaults() {
		try {
			Class<?> api = Class.forName("com.terraformersmc.modmenu.api.ModMenuApi");
			InvocationHandler handler = (proxy, method, args) -> switch (method.getName()) {
				case "hashCode" -> System.identityHashCode(proxy);
				case "equals" -> proxy == args[0];
				case "toString" -> "kfc-ultimate-entity-renderer (no settings screen on this version)";
				// Every method of the interface has a default; anything abstract added later answers null.
				default -> method.isDefault() ? InvocationHandler.invokeDefault(proxy, method, args) : null;
			};
			return Proxy.newProxyInstance(api.getClassLoader(), new Class<?>[] {api}, handler);
		} catch (ClassNotFoundException e) {
			throw new IllegalStateException(e);
		}
	}
}
