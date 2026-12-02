package dev.blockhider;

import org.jspecify.annotations.Nullable;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import dev.blockhider.storage.HiddenBlockStore;

/**
 * Findet den Block, der versteckt werden soll.
 *
 * <p>Ist der von Minecraft anvisierte Block schon versteckt, sieht man ihn ja nicht mehr.
 * Dann suchen wir entlang des Blickstrahls den ersten Block, der NICHT versteckt ist,
 * also den, den man tatsaechlich sieht.
 */
public final class BlockTargeting {
	/** Maximale Reichweite der Suche in Bloecken. */
	private static final double MAX_DISTANCE = 6.0;

	private BlockTargeting() {
	}

	/** Ziel anhand der Zielkreuz-Position von Minecraft. */
	public static @Nullable BlockPos findTarget(Minecraft mc) {
		HitResult hit = mc.hitResult;
		BlockPos vanilla = null;
		if (hit instanceof BlockHitResult blockHit && blockHit.getType() == HitResult.Type.BLOCK) {
			vanilla = blockHit.getBlockPos();
		}
		return resolve(mc, vanilla);
	}

	/** Wie {@link #findTarget(Minecraft)}, aber mit bereits bekanntem Treffer (z.B. aus dem Rechtsklick-Event). */
	public static @Nullable BlockPos resolve(Minecraft mc, @Nullable BlockPos vanillaHit) {
		if (vanillaHit != null && !HiddenBlockStore.isHidden(vanillaHit)) {
			return vanillaHit;
		}
		LocalPlayer player = mc.player;
		ClientLevel level = mc.level;
		if (player == null || level == null) {
			return null;
		}
		return march(level, player.getEyePosition(), player.getLookAngle());
	}

	/** Voxel-Raycast (Amanatides/Woo): erster sichtbarer, nicht versteckter, fester Block. */
	private static @Nullable BlockPos march(ClientLevel level, Vec3 origin, Vec3 dir) {
		int x = Mth.floor(origin.x);
		int y = Mth.floor(origin.y);
		int z = Mth.floor(origin.z);

		int stepX = dir.x > 0 ? 1 : -1;
		int stepY = dir.y > 0 ? 1 : -1;
		int stepZ = dir.z > 0 ? 1 : -1;

		double tDeltaX = dir.x == 0 ? Double.POSITIVE_INFINITY : Math.abs(1.0 / dir.x);
		double tDeltaY = dir.y == 0 ? Double.POSITIVE_INFINITY : Math.abs(1.0 / dir.y);
		double tDeltaZ = dir.z == 0 ? Double.POSITIVE_INFINITY : Math.abs(1.0 / dir.z);

		double tMaxX = dir.x == 0 ? Double.POSITIVE_INFINITY : (stepX > 0 ? x + 1 - origin.x : origin.x - x) * tDeltaX;
		double tMaxY = dir.y == 0 ? Double.POSITIVE_INFINITY : (stepY > 0 ? y + 1 - origin.y : origin.y - y) * tDeltaY;
		double tMaxZ = dir.z == 0 ? Double.POSITIVE_INFINITY : (stepZ > 0 ? z + 1 - origin.z : origin.z - z) * tDeltaZ;

		BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

		while (true) {
			double t;
			if (tMaxX < tMaxY && tMaxX < tMaxZ) {
				t = tMaxX;
				x += stepX;
				tMaxX += tDeltaX;
			} else if (tMaxY < tMaxZ) {
				t = tMaxY;
				y += stepY;
				tMaxY += tDeltaY;
			} else {
				t = tMaxZ;
				z += stepZ;
				tMaxZ += tDeltaZ;
			}

			if (t > MAX_DISTANCE) {
				return null;
			}

			cursor.set(x, y, z);
			if (HiddenBlockStore.isHidden(cursor)) {
				continue;
			}
			BlockState state = level.getBlockState(cursor);
			if (state.isAir() || state.getBlock() instanceof LiquidBlock) {
				continue;
			}
			return cursor.immutable();
		}
	}
}
