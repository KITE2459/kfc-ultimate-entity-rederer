package kite.ultimateentityrenderer.merged;

import net.fabricmc.api.ClientModInitializer;

/** The entrypoint on every version: hands over to the client initializer of the running build. */
public final class Entry implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		try {
			((ClientModInitializer) Class.forName(Variants.className("client.KfcUltimateEntityRendererClient"))
					.getDeclaredConstructor().newInstance()).onInitializeClient();
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException("kfc-ultimate-entity-renderer failed to start", e);
		}
	}
}
