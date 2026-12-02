package dev.blockhider;

import org.jspecify.annotations.Nullable;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;

import dev.blockhider.config.BlockHiderConfig;
import dev.blockhider.gui.HiddenBlocksScreen;
import dev.blockhider.storage.HiddenBlockStore;

public final class BlockHiderClient implements ClientModInitializer {
	public static final String MOD_ID = "blockhider";
	public static final Logger LOGGER = LoggerFactory.getLogger("BlockHider");

	private static KeyMapping openGuiKey;
	private static KeyMapping toggleModeKey;
	private static KeyMapping hideKey;

	/**
	 * Verhindert, dass ein gehaltener Rechtsklick (Minecraft wiederholt ihn alle 4 Ticks)
	 * Block fuer Block durch die Wand versteckt. Pro Klick wird genau ein Block versteckt.
	 */
	private static boolean armed = true;
	private static int tickCounter = 0;

	@Override
	public void onInitializeClient() {
		BlockHiderConfig.load();

		KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(MOD_ID, "main"));
		openGuiKey = KeyMappingHelper.registerKeyMapping(
				new KeyMapping("key.blockhider.open_gui", GLFW.GLFW_KEY_H, category));
		toggleModeKey = KeyMappingHelper.registerKeyMapping(
				new KeyMapping("key.blockhider.toggle_mode", GLFW.GLFW_KEY_K, category));
		hideKey = KeyMappingHelper.registerKeyMapping(
				new KeyMapping("key.blockhider.hide_block", GLFW.GLFW_KEY_UNKNOWN, category));

		ClientTickEvents.END_CLIENT_TICK.register(BlockHiderClient::onTick);
		UseBlockCallback.EVENT.register((player, level, hand, hitResult) -> onUseBlock(player, hitResult.getBlockPos()));

		// Auswahl-Umrandung (Outline) versteckter Bloecke unterdruecken. false = nicht zeichnen.
		LevelRenderEvents.BEFORE_BLOCK_OUTLINE.register((context, outlineState) -> !HiddenBlockStore.isHidden(outlineState.pos()));

		LOGGER.info("Block Hider geladen.");
	}

	// ------------------------------------------------------------------ Rechtsklick

	private static InteractionResult onUseBlock(Player player, BlockPos vanillaHit) {
		Minecraft mc = Minecraft.getInstance();

		// Nur der lokale Spieler. (Im Singleplayer feuert das Event auch fuer den internen Server.)
		if (player != mc.player || !BlockHiderConfig.get().hideOnRightClick || mc.gui.screen() != null) {
			return InteractionResult.PASS;
		}

		if (armed) {
			armed = false;
			hideTarget(mc, BlockTargeting.resolve(mc, vanillaHit));
		}
		// Normale Aktion (Platzieren, Kiste oeffnen, ...) in jedem Fall abbrechen.
		return InteractionResult.SUCCESS;
	}

	// ------------------------------------------------------------------ Tick

	private static void onTick(Minecraft mc) {
		HiddenBlockStore.tick(mc);

		if (!mc.options.keyUse.isDown()) {
			armed = true;
		}

		while (openGuiKey.consumeClick()) {
			if (mc.level != null && mc.gui.screen() == null) {
				mc.gui.setScreen(new HiddenBlocksScreen(null));
			}
		}

		while (toggleModeKey.consumeClick()) {
			BlockHiderConfig config = BlockHiderConfig.get();
			config.hideOnRightClick = !config.hideOnRightClick;
			BlockHiderConfig.save();
			message(mc, Component.translatable(config.hideOnRightClick
					? "blockhider.msg.mode_on" : "blockhider.msg.mode_off"), true);
		}

		while (hideKey.consumeClick()) {
			if (mc.level != null && mc.gui.screen() == null) {
				hideTarget(mc, BlockTargeting.findTarget(mc));
			}
		}

		if (BlockHiderConfig.get().markHiddenBlocks && ++tickCounter % 10 == 0) {
			spawnMarkers(mc);
		}
	}

	private static void hideTarget(Minecraft mc, @Nullable BlockPos target) {
		if (target == null) {
			message(mc, Component.translatable("blockhider.msg.nothing"), false);
			return;
		}
		if (HiddenBlockStore.hide(mc, target)) {
			message(mc, Component.translatable("blockhider.msg.hidden",
					target.getX(), target.getY(), target.getZ()), false);
		}
	}

	private static void message(Minecraft mc, Component text, boolean always) {
		if (always || BlockHiderConfig.get().feedback) {
			mc.gui.hud.setOverlayMessage(text, false);
		}
	}

	/** Optionale Markierung: kleine Partikel in der Mitte versteckter Bloecke in der Naehe. */
	private static void spawnMarkers(Minecraft mc) {
		LocalPlayer player = mc.player;
		if (player == null || mc.level == null) {
			return;
		}
		if (!HiddenBlockStore.hasHidden()) {
			return;
		}
		int spawned = 0;
		for (BlockPos pos : HiddenBlockStore.activePositions()) {
			double cx = pos.getX() + 0.5;
			double cy = pos.getY() + 0.5;
			double cz = pos.getZ() + 0.5;
			if (player.distanceToSqr(cx, cy, cz) > 24 * 24) {
				continue;
			}
			mc.level.addParticle(ParticleTypes.END_ROD, cx, cy, cz, 0.0, 0.0, 0.0);
			if (++spawned >= 64) {
				break;
			}
		}
	}
}
