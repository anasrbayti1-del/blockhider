package dev.blockhider.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import net.minecraft.client.renderer.chunk.RenderSectionRegion;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import dev.blockhider.storage.HiddenBlockStore;

/**
 * Vanilla-Chunk-Meshing: Der Mesher fragt ueber diese Region die Bloecke ab.
 * Fuer versteckte Positionen melden wir Luft. Dadurch
 * <ul>
 *   <li>wird der Block selbst nicht gebaut, und</li>
 *   <li>die Nachbarbloecke sehen "Luft" und zeichnen ihre Flaechen zum versteckten Block
 *       (kein Loch, kein Artefakt).</li>
 * </ul>
 * Die echte Welt (ClientLevel) bleibt unveraendert, Kollision und Server sind nicht betroffen.
 */
@Mixin(RenderSectionRegion.class)
public abstract class RenderSectionRegionMixin {
	@ModifyReturnValue(method = "getBlockState", at = @At("RETURN"))
	private BlockState blockhider$hideBlock(BlockState original, BlockPos pos) {
		if (HiddenBlockStore.isHidden(pos)) {
			return Blocks.AIR.defaultBlockState();
		}
		return original;
	}
}
