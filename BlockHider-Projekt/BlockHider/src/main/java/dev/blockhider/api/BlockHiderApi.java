package dev.blockhider.api;

import net.minecraft.core.BlockPos;

import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;

import dev.blockhider.config.BlockHiderConfig;
import dev.blockhider.storage.HiddenBlockStore;

/**
 * Oeffentliche Schnittstelle fuer andere Client-Mods (z.B. Block-ESP-Renderer).
 *
 * <p>Alle Methoden beziehen sich auf die Dimension, in der sich der Spieler gerade befindet.
 * Sie sind thread-sicher und allokationsfrei und duerfen auch aus Render-Threads aufgerufen werden.
 *
 * <p>Der Mod erzwingt nichts bei anderen Mods: Ein ESP-Mod muss diese API selbst abfragen.
 */
public final class BlockHiderApi {
	/** Wird ausgeloest, wenn sich die Liste der versteckten Bloecke geaendert hat (Client-Thread). */
	public static final Event<HiddenBlocksChanged> CHANGED = EventFactory.createArrayBacked(
			HiddenBlocksChanged.class,
			listeners -> () -> {
				for (HiddenBlocksChanged listener : listeners) {
					listener.onChanged();
				}
			});

	private BlockHiderApi() {
	}

	/** Ist diese Position vom Spieler versteckt worden? */
	public static boolean isHidden(BlockPos pos) {
		return HiddenBlockStore.isHidden(pos);
	}

	public static boolean isHidden(int x, int y, int z) {
		return HiddenBlockStore.isHidden(x, y, z);
	}

	/**
	 * Sollte ein ESP-/Overlay-Renderer diese Position NICHT darstellen?
	 * Ist {@code true}, wenn die Position versteckt ist UND die Option "ESP-Schutz" aktiv ist.
	 * Das ist die Methode, die ESP-Mods abfragen sollten.
	 */
	public static boolean shouldSuppressOverlay(BlockPos pos) {
		return BlockHiderConfig.get().espProtection && HiddenBlockStore.isHidden(pos);
	}

	public static boolean shouldSuppressOverlay(int x, int y, int z) {
		return BlockHiderConfig.get().espProtection && HiddenBlockStore.isHidden(x, y, z);
	}

	public static void fireChanged() {
		CHANGED.invoker().onChanged();
	}

	@FunctionalInterface
	public interface HiddenBlocksChanged {
		void onChanged();
	}
}
