package dev.blockhider.gui;

import java.util.function.Consumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import net.minecraft.network.chat.Component;

import dev.blockhider.config.BlockHiderConfig;

/**
 * Einstellungsbildschirm, erreichbar ueber Mod Menu.
 * Die Tasten selbst aenderst du wie ueblich unter Optionen > Steuerung > Tasten > "Block Hider".
 */
public class BlockHiderConfigScreen extends OptionsSubScreen {
	public BlockHiderConfigScreen(Screen parent) {
		super(parent, Minecraft.getInstance().options, Component.translatable("blockhider.options.title"));
	}

	@Override
	protected void addOptions() {
		if (this.list == null) {
			return;
		}
		BlockHiderConfig config = BlockHiderConfig.get();
		this.list.addSmall(new OptionInstance<?>[] {
				toggle("blockhider.option.hide_on_right_click", config.hideOnRightClick, v -> config.hideOnRightClick = v),
				toggle("blockhider.option.feedback", config.feedback, v -> config.feedback = v),
				toggle("blockhider.option.esp_protection", config.espProtection, v -> config.espProtection = v),
				toggle("blockhider.option.mark_hidden", config.markHiddenBlocks, v -> config.markHiddenBlocks = v),
				toggle("blockhider.option.suppress_particles", config.suppressParticles, v -> config.suppressParticles = v)
		});
	}

	private static OptionInstance<Boolean> toggle(String key, boolean initial, Consumer<Boolean> setter) {
		return new OptionInstance<>(
				key,
				OptionInstance.noTooltip(),
				(caption, value) -> Component.empty()
						.append(caption)
						.append(": ")
						.append(Component.translatable(value ? "options.on" : "options.off")),
				OptionInstance.BOOLEAN_VALUES,
				initial,
				setter);
	}

	@Override
	public void removed() {
		BlockHiderConfig.save();
	}
}
