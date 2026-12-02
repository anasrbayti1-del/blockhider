package dev.blockhider.gui;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

/** Mod-Menu-Integration (Entrypoint "modmenu"). Wird nur geladen, wenn Mod Menu installiert ist. */
public class BlockHiderModMenu implements ModMenuApi {
	@Override
	public ConfigScreenFactory<?> getModConfigScreenFactory() {
		return BlockHiderConfigScreen::new;
	}
}
