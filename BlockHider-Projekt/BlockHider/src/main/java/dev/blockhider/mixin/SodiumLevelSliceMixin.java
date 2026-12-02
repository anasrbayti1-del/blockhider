package dev.blockhider.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import dev.blockhider.storage.HiddenBlockStore;

/**
 * Sodium-Kompatibilitaet. Sodium ersetzt den Vanilla-Mesher und liest Bloecke ueber
 * {@code LevelSlice#getBlockState(int, int, int)} (die BlockPos-Variante ruft diese auf).
 *
 * <p>{@link Pseudo}: Ist Sodium nicht installiert, wird dieses Mixin einfach uebersprungen.
 * Aendert Sodium die Klasse in einer spaeteren Version, bleibt nur dieser Hook wirkungslos
 * (require = 0), der Rest des Mods funktioniert weiter.
 */
@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.world.LevelSlice")
public abstract class SodiumLevelSliceMixin {
	@ModifyReturnValue(
			method = "getBlockState(III)Lnet/minecraft/world/level/block/state/BlockState;",
			at = @At("RETURN"),
			require = 0)
	private BlockState blockhider$hideBlock(BlockState original, int x, int y, int z) {
		if (HiddenBlockStore.isHidden(x, y, z)) {
			return Blocks.AIR.defaultBlockState();
		}
		return original;
	}
}
