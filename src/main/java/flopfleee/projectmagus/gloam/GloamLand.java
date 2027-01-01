package flopfleee.projectmagus.gloam;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Where the two places are that there is only ever one of, and the bits and pieces that everything out there is built with. */
public final class GloamLand {
	/** How high the ground is round anything that had to have somewhere flat. */
	public static final int FLOOR = 68;
	/** Where the water comes up to. */
	public static final int WATER = 62;
	/** How much ground each of the two takes up, and how much of it nobody may touch. */
	public static final int LODGE = 32, GLADE = 46, DOOR = 9;
	/** How far she will let you go. */
	public static final double RING = 31;
	public static final Vec3 ARRIVAL = new Vec3(0.5, FLOOR, 5.5);
	public static final BlockPos ARCH = new BlockPos(0, FLOOR, -1);
	private static volatile int lodgeX = -380, lodgeZ = 300, gladeX = -600, gladeZ = 160;

	private GloamLand() {
	}

	static void settle(long seed) {
		java.util.Random random = new java.util.Random(seed * 0x2545F491L + 90210);
		double a = random.nextDouble() * Math.PI * 2, far = 430 + random.nextInt(120);
		lodgeX = (int) Math.round(Math.cos(a) * far);
		lodgeZ = (int) Math.round(Math.sin(a) * far);
		// Further in again. Nobody gets to her without going past the place where she used to live.
		double b = a + (random.nextBoolean() ? 1 : -1) * (0.5 + random.nextDouble() * 0.4);
		gladeX = (int) Math.round(lodgeX + Math.cos(b) * 215);
		gladeZ = (int) Math.round(lodgeZ + Math.sin(b) * 215);
	}

	public static BlockPos lodge() {
		return new BlockPos(lodgeX, FLOOR, lodgeZ);
	}

	public static BlockPos glade() {
		return new BlockPos(gladeX, FLOOR, gladeZ);
	}

	/** On the step outside, for anybody who has been before. */
	public static Vec3 doorstep() {
		return new Vec3(lodgeX + 0.5, FLOOR, lodgeZ + 24.5);
	}

	/** Under the tree, where she sits. */
	public static Vec3 seat() {
		return new Vec3(gladeX + 0.5, FLOOR, gladeZ - 11.4);
	}

	/** The four lanterns that she would rather you left alone. */
	public static BlockPos lantern(int which) {
		int[][] at = {{15, 11}, {-15, 11}, {17, -9}, {-17, -9}};
		return new BlockPos(gladeX + at[which][0], FLOOR + 3, gladeZ + at[which][1]);
	}

	public static final int LANTERNS = 4;

	/** Where the two things are that there are to use in the Lodge. */
	public static BlockPos loom() {
		return new BlockPos(lodgeX, FLOOR + 1, lodgeZ + 2);
	}

	public static BlockPos basin() {
		return new BlockPos(lodgeX, FLOOR + 1, lodgeZ - 9);
	}

	public static boolean indoors(Vec3 at) {
		return indoors(at, lodge());
	}

	public static boolean indoors(Vec3 at, BlockPos lodge) {
		return Math.abs(at.x - lodge.getX() - 0.5) < 11.5 && Math.abs(at.z - lodge.getZ() - 0.5) < 18.5 && at.y > FLOOR - 2 && at.y < FLOOR + 20;
	}

	static BlockState of(Block block) {
		return block.defaultBlockState();
	}

	static int grain(int x, int y, int z) {
		int h = x * 374761393 + y * 1103515245 + z * 668265263;
		h = (h ^ h >>> 13) * 1274126177;
		return (h ^ h >>> 16) & 0x7FFFFFFF;
	}

	/** Old stone, going green. */
	static BlockState stone(int x, int y, int z) {
		int g = grain(x, y, z) % 12;
		return of(g < 2 ? Blocks.MOSSY_STONE_BRICKS : g < 4 ? Blocks.CRACKED_STONE_BRICKS : g == 4 ? Blocks.MOSSY_COBBLESTONE : Blocks.STONE_BRICKS);
	}
}
