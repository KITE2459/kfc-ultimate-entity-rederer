package kite.ultimateentityrenderer.merged;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

/**
 * The Mod Menu entrypoint on every version. Fabric only accepts a class that really implements
 * {@link ModMenuApi} (a field typed Object, as this used to be, is refused with "cannot be cast"), so this
 * is the one place in the shared code that names a Mod Menu class. Fabric loads an entrypoint class only
 * when its consumer asks, so without Mod Menu this class is never loaded; it touches nothing of Minecraft.
 * The screen itself belongs to the running build and is reached by name, like the client initializer.
 */
public final class ModMenuEntry implements ModMenuApi {
	@Override
	public ConfigScreenFactory<?> getModConfigScreenFactory() {
		try {
			return ((ModMenuApi) Class.forName(Variants.className("client.gui.DroModMenu"))
					.getDeclaredConstructor().newInstance()).getModConfigScreenFactory();
		} catch (ClassNotFoundException noScreenInThisBuild) {
			return ModMenuApi.super.getModConfigScreenFactory();
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException("kfc-ultimate-entity-renderer: could not open its settings screen", e);
		}
	}
}
