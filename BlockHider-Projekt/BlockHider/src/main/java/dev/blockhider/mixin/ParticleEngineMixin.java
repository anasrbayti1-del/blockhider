package dev.blockhider.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

import dev.blockhider.config.BlockHiderConfig;
import dev.blockhider.storage.HiddenBlockStore;

/**
 * Unterdrueckt Bruch- und Abbau-Partikel versteckter Bloecke.
 * Optionaler Mixin (liegt in blockhider.compat.mixins.json, require = 0):
 * Passt eine Signatur nicht, geht nur dieses Detail verloren.
 */
@Mixin(ParticleEngine.class)
public abstract class ParticleEngineMixin {
	@Inject(method = "destroy", at = @At("HEAD"), cancellable = true, require = 0)
	private void blockhider$noDestroyParticles(BlockPos pos, BlockState state, CallbackInfo ci) {
		if (BlockHiderConfig.get().suppressParticles && HiddenBlockStore.isHidden(pos)) {
			ci.cancel();
		}
	}

	@Inject(method = "crack", at = @At("HEAD"), cancellable = true, require = 0)
	private void blockhider$noCrackParticles(BlockPos pos, Direction side, CallbackInfo ci) {
		if (BlockHiderConfig.get().suppressParticles && HiddenBlockStore.isHidden(pos)) {
			ci.cancel();
		}
	}
}
