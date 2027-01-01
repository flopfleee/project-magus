package flopfleee.projectmagus.kiln;

import static flopfleee.projectmagus.kiln.KilnForge.brick;
import static flopfleee.projectmagus.kiln.KilnForge.grain;
import static flopfleee.projectmagus.kiln.KilnForge.of;

import flopfleee.projectmagus.ritual.MagusBlocks;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * The inside of the great volcano, where she had room to work on something that wouldn't fit in the Forge. What she worked
 * with is still there: four vents for getting metal hot, and three tanks for cooling it down again.
 */
public final class KilnArena {
	public static final int VENTS = 4, TANKS = 3;
	private static final double STAIR = 3.5;

	private KilnArena() {
	}

	/** Where each of them is, counted round from just past the stairs. */
	public static Vec3 vent(Volcano mould, int which) {
		double a = mould.angle() + Math.PI / 4 + which * Math.PI / 2;
		return new Vec3(mould.x() + 0.5 + Math.round(Math.cos(a) * 17), Volcano.ARENA, mould.z() + 0.5 + Math.round(Math.sin(a) * 17));
	}

	public static Vec3 tank(Volcano mould, int which) {
		double a = mould.angle() + Math.PI / 2 + which * Math.PI / 2;
		return new Vec3(mould.x() + 0.5 + Math.round(Math.cos(a) * 25), Volcano.ARENA, mould.z() + 0.5 + Math.round(Math.sin(a) * 25));
	}

	/** Cut straight in through the side of it. */
	static double stairs(Volcano mould, int x, int z, double r, double height) {
		Vec3 ahead = mould.ahead();
		double dx = x - mould.x(), dz = z - mould.z();
		double along = dx * ahead.x + dz * ahead.z, across = Math.abs(dx * -ahead.z + dz * ahead.x);
		if (along < Volcano.ARENA_WIDE - 2 || across > STAIR + 3) {
			return height;
		}
		double end = Volcano.Size.MOULD.wide - 1;
		double tread = Mth.lerp(Mth.clamp((along - Volcano.ARENA_WIDE) / (end - Volcano.ARENA_WIDE), 0, 1), Volcano.ARENA - 1, mould.base());
		return across <= STAIR ? tread : Math.max(Math.min(height, tread + 2 + (across - STAIR) * 5), tread + 1);
	}

	static BlockState at(Volcano mould, int x, int y, int z, double r) {
		int up = y - Volcano.ARENA;
		Vec3 ahead = mould.ahead();
		double dx = x - mould.x(), dz = z - mould.z();
		double along = dx * ahead.x + dz * ahead.z, across = dx * -ahead.z + dz * ahead.x;
		if (r >= Volcano.ARENA_WIDE) {
			if (along > 0 && Math.abs(across) <= STAIR + 1.2 && r < Volcano.Size.MOULD.wide) {
				int tread = (int) Math.round(stairs(mould, x, z, r, 0));
				if (Math.abs(across) <= STAIR) {
					return y == tread ? of(Math.abs(across) < 1 ? Blocks.POLISHED_BLACKSTONE : grain(x, 3, z) % 5 == 0 ? Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS : Blocks.POLISHED_BLACKSTONE_BRICKS) : y > tread ? of(Blocks.AIR) : null;
				}
				// A light every so often, or nobody would get up here in one piece.
				int over = y - tread;
				return Math.floorMod((int) Math.round(along), 11) == 0 && over > 0 && over <= 5 ? of(over < 4 ? Blocks.POLISHED_BLACKSTONE_WALL : over == 4 ? Blocks.MAGMA_BLOCK : Blocks.FIRE) : null;
			}
			return null;
		}
		if (up >= 0) {
			for (int i = 0; i < TANKS; i++) {
				Vec3 tank = tank(mould, i);
				int tx = Math.abs(x - Mth.floor(tank.x)), tz = Math.abs(z - Mth.floor(tank.z));
				if (tx <= 2 && tz <= 2) {
					return tank(tx, tz, up);
				}
			}
			return of(Blocks.AIR);
		}
		if (up < -1) {
			return up > -6 ? of(grain(x, y, z) % 11 == 0 ? Blocks.MAGMA_BLOCK : Blocks.BLACKSTONE) : null;
		}
		for (int i = 0; i < VENTS; i++) {
			Vec3 vent = vent(mould, i);
			double far = Math.hypot(x + 0.5 - vent.x, z + 0.5 - vent.z);
			if (far < 3.4) {
				return of(far < 2.2 ? Blocks.MAGMA_BLOCK : Blocks.CHISELED_POLISHED_BLACKSTONE);
			}
		}
		// What he was cast in. She never filled it back in.
		double au = Math.abs(across), v = along;
		boolean body = au <= 2.6 && v > -5 && v < 3 || au <= 1.6 && v >= 3 && v < 6 || au > 3 && au <= 5 && v > -4 && v < 3 || au > 0.6 && au <= 2.6 && v <= -5 && v > -11;
		if (body) {
			return MagusBlocks.SAND_BED.defaultBlockState();
		}
		if (au <= 7 && Math.abs(v + 2.5) <= 10) {
			return of(au > 6 || Math.abs(v + 2.5) > 9 ? Blocks.CHISELED_DEEPSLATE : Blocks.DEEPSLATE_TILES);
		}
		if (Math.abs(r - 13.5) < 0.6 || Math.abs(r - 29.5) < 0.6) {
			return of(Blocks.GILDED_BLACKSTONE);
		}
		if (Math.abs(r - 22) < 0.6) {
			return of(Blocks.POLISHED_BASALT);
		}
		int g = grain(x, 7, z) % 23;
		return g == 0 ? of(Blocks.MAGMA_BLOCK) : g < 4 ? of(Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS) : brick(x, y, z);
	}

	/** Iron legs, and a great square tub of water on top of them with a hatch in the bottom. */
	private static BlockState tank(int tx, int tz, int up) {
		boolean corner = tx == 2 && tz == 2, wall = tx == 2 || tz == 2;
		if (up < 5) {
			return of(corner ? Blocks.POLISHED_BASALT : Blocks.AIR);
		}
		if (up == 5) {
			return of(tx == 0 && tz == 0 ? Blocks.IRON_TRAPDOOR : Blocks.CHISELED_DEEPSLATE);
		}
		if (up < 9) {
			return of(wall ? up == 8 || corner ? Blocks.DEEPSLATE_BRICKS : up == 7 && tx + tz == 2 ? Blocks.IRON_BARS : Blocks.DEEPSLATE_TILES : Blocks.WATER);
		}
		return of(Blocks.AIR);
	}
}
