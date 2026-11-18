package kite.ultimateentityrenderer.client.gui;

//? if >=1.21 {

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

/** Puts the config screen behind the Configure button in Mod Menu. Only loaded when Mod Menu is. */
public final class DroModMenu implements ModMenuApi {
	@Override
	public ConfigScreenFactory<?> getModConfigScreenFactory() {
		return DroConfigScreen::new;
	}
}
//?}
