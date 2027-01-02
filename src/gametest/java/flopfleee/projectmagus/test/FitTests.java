package flopfleee.projectmagus.test;

import flopfleee.projectmagus.duel.BoardBlock;
import flopfleee.projectmagus.gloam.GloamStation;
import flopfleee.projectmagus.item.MagusItems;
import flopfleee.projectmagus.kiln.StationBlock;
import flopfleee.projectmagus.kiln.StationBlock.Kind;
import flopfleee.projectmagus.kiln.StationBlockEntity;
import flopfleee.projectmagus.ritual.MagusBlocks;
import flopfleee.projectmagus.ritual.Solid;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Whether things are the shape that they look. */
public class FitTests {
	private static final String ARENA = "projectmagus-test:arena";

	private static void check(GameTestHelper helper, boolean good, String why) {
		helper.assertTrue(good, Component.literal(why));
	}

	private static boolean solid(ServerLevel level, Vec3 at, boolean collides) {
		BlockPos pos = BlockPos.containing(at);
		BlockState state = level.getBlockState(pos);
		VoxelShape shape = collides ? state.getCollisionShape(level, pos) : state.getShape(level, pos);
		Vec3 in = at.subtract(Vec3.atLowerCornerOf(pos));
		return shape.toAabbs().stream().anyMatch(box -> box.contains(in));
	}

	/** Goes over it a bit at a time, and everywhere just outside it, and asks the world whether there is anything there. */
	private static void same(GameTestHelper helper, String name, Solid solid, BlockPos core, Direction facing, boolean collides) {
		ServerLevel level = helper.getLevel();
		var boxes = solid.boxes().stream().map(box -> Solid.turned(box, facing).move(core)).toList();
		AABB all = boxes.stream().reduce(AABB::minmax).orElseThrow().inflate(0.4);
		int inside = 0;
		for (AABB box : boxes) {
			if (box.getCenter().y > core.getY() && solid(level, box.getCenter(), collides)) {
				inside++;
			}
		}
		for (double x = all.minX; x < all.maxX; x += 0.17) {
			for (double y = Math.max(core.getY() + 0.01, all.minY); y < all.maxY; y += 0.17) {
				for (double z = all.minZ; z < all.maxZ; z += 0.17) {
					Vec3 at = new Vec3(x, y, z);
					boolean there = boxes.stream().anyMatch(box -> box.deflate(0.04).contains(at));
					boolean near = boxes.stream().anyMatch(box -> box.inflate(0.04).contains(at));
					if (there) {
						inside++;
						check(helper, solid(level, at, collides), name + " facing " + facing + " should be solid at " + at.subtract(Vec3.atLowerCornerOf(core)));
					} else if (!near) {
						check(helper, !solid(level, at, collides), name + " facing " + facing + " shouldn't be anywhere near " + at.subtract(Vec3.atLowerCornerOf(core)));
					}
				}
			}
		}
		check(helper, inside > 0, name + " should be somewhere");
	}

	private static void clean(GameTestHelper helper) {
		for (BlockPos at : BlockPos.betweenClosed(0, 1, 0, 20, 8, 20)) {
			if (!helper.getBlockState(at).isAir()) {
				helper.setBlock(at, Blocks.AIR);
			}
		}
	}

	@GameTest(structure = ARENA, maxTicks = 40)
	public void everythingInTheForgeIsTheShapeThatItLooks(GameTestHelper helper) {
		BlockPos middle = new BlockPos(10, 1, 10), core = helper.absolutePos(middle);
		for (Kind kind : Kind.ALL) {
			for (Direction facing : Direction.Plane.HORIZONTAL) {
				clean(helper);
				helper.setBlock(middle, MagusBlocks.STATIONS.get(kind).defaultBlockState().setValue(StationBlock.FACING, facing));
				StationBlock.fit(helper.getLevel(), core);
				same(helper, kind.id(), kind.solid(), core, facing, false);
				if (kind != Kind.DOOR) {
					same(helper, kind.id(), kind.solid(), core, facing, true);
				}
				for (BlockPos cell : kind.solid().cells(facing).keySet()) {
					if (cell.getY() >= 0) {
						check(helper, StationBlock.at(helper.getLevel(), core.offset(cell)) instanceof StationBlockEntity station && station.kind() == kind, kind + " should be there to use from " + cell);
					}
				}
			}
		}
		clean(helper);
		helper.succeed();
	}

	@GameTest(structure = ARENA, maxTicks = 40)
	public void theAnvilIsOnlyAsBigAsAnAnvil(GameTestHelper helper) {
		clean(helper);
		ServerLevel level = helper.getLevel();
		BlockPos core = helper.absolutePos(new BlockPos(10, 1, 10));
		helper.setBlock(new BlockPos(10, 1, 10), MagusBlocks.STATIONS.get(Kind.ANVIL).defaultBlockState().setValue(StationBlock.FACING, Direction.SOUTH));
		StationBlock.fit(level, core);
		ServerPlayer player = MockPlayers.survival(helper, new Vec3(10.5, 3, 10.5));
		Vec3 over = Vec3.atBottomCenterOf(core);
		// Straight down past the side of it, where the block that it is in still carries on.
		HitResult beside = level.clip(new ClipContext(over.add(0, 2, 0.45), over.add(0, -0.5, 0.45), ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
		check(helper, beside instanceof BlockHitResult hit && hit.getBlockPos().equals(core.below()), "you should be able to see the floor beside it");
		HitResult top = level.clip(new ClipContext(over.add(0, 2, 0), over, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
		check(helper, Math.abs(top.getLocation().y - core.getY() - StationBlockEntity.FACE) < 0.01, "the top of it should be where it looks");
		check(helper, level.noCollision(player, new AABB(over.add(-0.3, 0, 0.45), over.add(0.3, 1.8, 1.05))), "and there should be room to stand right up against it");
		helper.succeed();
	}

	@GameTest(structure = ARENA, maxTicks = 40)
	public void theLoomAndTheBasinAreTheShapeThatTheyLook(GameTestHelper helper) {
		BlockPos middle = new BlockPos(10, 1, 10), core = helper.absolutePos(middle);
		for (var block : new net.minecraft.world.level.block.Block[]{MagusBlocks.LOOM, MagusBlocks.BASIN}) {
			clean(helper);
			helper.setBlock(middle, block);
			GloamStation.fit(helper.getLevel(), core);
			same(helper, block.getDescriptionId(), ((GloamStation) block).solid(), core, Direction.SOUTH, true);
		}
		clean(helper);
		helper.succeed();
	}

	@GameTest(structure = ARENA, maxTicks = 40)
	public void theBoardComesDownInOnePiece(GameTestHelper helper) {
		clean(helper);
		ServerLevel level = helper.getLevel();
		ServerPlayer player = MockPlayers.survival(helper, new Vec3(10.5, 1, 10.5));
		for (Direction facing : Direction.Plane.HORIZONTAL) {
			BlockPos middle = new BlockPos(10, 4, 10), core = helper.absolutePos(middle);
			helper.setBlock(middle, MagusBlocks.BOARD.defaultBlockState().setValue(BoardBlock.FACING, facing));
			Direction side = facing.getClockWise();
			for (int along = -1; along <= 1; along++) {
				for (int up = -1; up <= 1; up++) {
					check(helper, level.getBlockState(core.relative(side, along).above(up)).is(MagusBlocks.BOARD), "the board should hang across " + along + ", " + up + " facing " + facing);
				}
			}
			// The back of it is against whatever it is hung on.
			VoxelShape shape = level.getBlockState(core).getShape(level, core, CollisionContext.empty());
			check(helper, facing.getAxisDirection() == Direction.AxisDirection.POSITIVE ? shape.min(facing.getAxis()) == 0 && shape.max(facing.getAxis()) < 0.2 : shape.max(facing.getAxis()) == 1 && shape.min(facing.getAxis()) > 0.8, "and be flat against the wall, facing " + facing);
			player.gameMode.destroyBlock(core.relative(side).above());
			for (BlockPos at : BlockPos.betweenClosed(core.offset(-1, -1, -1), core.offset(1, 1, 1))) {
				check(helper, level.getBlockState(at).isAir(), "none of it should be left, facing " + facing);
			}
			var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(core).inflate(4));
			check(helper, drops.size() == 1 && drops.getFirst().getItem().is(MagusBlocks.BOARD_ITEM), "and there should be one board to pick up, not " + drops.size());
			drops.forEach(ItemEntity::discard);
		}
		helper.succeed();
	}

	/** Nothing should ever show somebody the name of a line in a file. */
	@GameTest
	public void nothingIsMissingItsWords(GameTestHelper helper) {
		Language words = Language.getInstance();
		for (var id : net.minecraft.core.registries.BuiltInRegistries.ITEM.keySet()) {
			if (!id.getNamespace().equals("projectmagus")) {
				continue;
			}
			var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(id);
			check(helper, words.has(item.getDescriptionId()), id + " has no name");
			if (item instanceof flopfleee.projectmagus.item.BossEggItem) {
				check(helper, words.has(item.getDescriptionId() + ".tooltip"), id + " has nothing to say for itself");
			}
			var lines = new java.util.ArrayList<Component>();
			item.getDefaultInstance().getItem().appendHoverText(item.getDefaultInstance(), net.minecraft.world.item.Item.TooltipContext.of(helper.getLevel()), net.minecraft.world.item.component.TooltipDisplay.DEFAULT, lines::add, net.minecraft.world.item.TooltipFlag.NORMAL);
			for (Component line : lines) {
				check(helper, !line.getString().matches(".*(item|block|message|screen|hint)\\.projectmagus\\..*"), id + " says " + line.getString());
			}
		}
		helper.succeed();
	}
}
