package flopfleee.projectmagus.ritual;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import flopfleee.projectmagus.ProjectMagus;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The shape of something that is bigger than the block it happens in: the boxes that it is drawn with, cut up between all
 * of the blocks that they reach into. Taken from the model itself wherever that is possible, so that the two can't disagree.
 */
public final class Solid {
	/** Nobody can tell that this much of one is missing. */
	private static final double SLIVER = 0.03;
	private final List<AABB> boxes;
	private final Map<Direction, Map<BlockPos, VoxelShape>> cut = new HashMap<>();

	private Solid(List<AABB> boxes) {
		this.boxes = List.copyOf(boxes);
	}

	/** Put together a box at a time, in sixteenths of a block from the middle of the floor, as the models are. */
	public static final class Builder {
		private final List<AABB> boxes = new ArrayList<>();

		public Builder box(double x, double y, double z, double wide, double tall, double deep) {
			boxes.add(new AABB(x, y, z, x + wide, y + tall, z + deep));
			return this;
		}

		/** Every box in one of the models, or only the ones in some of its bones. */
		public Builder model(String name, String... bones) {
			return model(name, 1, 1, 1, 0, bones);
		}

		/** @param lift how far up it is put, after it has been stretched */
		public Builder model(String name, double sx, double sy, double sz, double lift, String... bones) {
			Set<String> only = Set.of(bones);
			try (Reader in = new InputStreamReader(Objects.requireNonNull(Solid.class.getResourceAsStream("/assets/" + ProjectMagus.MOD_ID + "/geo/" + name + ".geo.json"), name), StandardCharsets.UTF_8)) {
				for (var bone : JsonParser.parseReader(in).getAsJsonObject().getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject().getAsJsonArray("bones")) {
					JsonObject it = bone.getAsJsonObject();
					if (!it.has("cubes") || !only.isEmpty() && !only.contains(it.get("name").getAsString())) {
						continue;
					}
					for (var cube : it.getAsJsonArray("cubes")) {
						JsonArray from = cube.getAsJsonObject().getAsJsonArray("origin"), size = cube.getAsJsonObject().getAsJsonArray("size");
						box(from.get(0).getAsDouble() * sx, from.get(1).getAsDouble() * sy + lift, from.get(2).getAsDouble() * sz, size.get(0).getAsDouble() * sx, size.get(1).getAsDouble() * sy, size.get(2).getAsDouble() * sz);
					}
				}
			} catch (IOException e) {
				throw new IllegalStateException(name, e);
			}
			return this;
		}

		public Solid build() {
			return new Solid(boxes);
		}
	}

	/** One box, turned to face the right way and measured in blocks from the corner of the block that it all happens in. */
	public static AABB turned(AABB box, Direction facing) {
		double x0 = box.minX / 16, x1 = box.maxX / 16, z0 = box.minZ / 16, z1 = box.maxZ / 16, y0 = box.minY / 16, y1 = box.maxY / 16;
		return switch (facing) {
			case NORTH -> new AABB(0.5 - x1, y0, 0.5 + z0, 0.5 - x0, y1, 0.5 + z1);
			case WEST -> new AABB(0.5 + z0, y0, 0.5 + x0, 0.5 + z1, y1, 0.5 + x1);
			case EAST -> new AABB(0.5 - z1, y0, 0.5 - x1, 0.5 - z0, y1, 0.5 - x0);
			default -> new AABB(0.5 + x0, y0, 0.5 - z1, 0.5 + x1, y1, 0.5 - z0);
		};
	}

	/** As much of one box as there is in one block, which might be nothing. */
	public static VoxelShape within(AABB box, BlockPos cell) {
		AABB in = box.move(-cell.getX(), -cell.getY(), -cell.getZ());
		double x0 = Math.max(0, in.minX), y0 = Math.max(0, in.minY), z0 = Math.max(0, in.minZ);
		double x1 = Math.min(1, in.maxX), y1 = Math.min(1, in.maxY), z1 = Math.min(1, in.maxZ);
		return x1 - x0 < SLIVER || y1 - y0 < SLIVER || z1 - z0 < SLIVER ? Shapes.empty() : Shapes.create(x0, y0, z0, x1, y1, z1);
	}

	public List<AABB> boxes() {
		return boxes;
	}

	/** Every block that some of it is in, and how much, by how far that is from the middle. */
	public synchronized Map<BlockPos, VoxelShape> cells(Direction facing) {
		return cut.computeIfAbsent(facing, way -> {
			Map<BlockPos, VoxelShape> cells = new HashMap<>();
			for (AABB box : boxes) {
				AABB at = turned(box, way);
				for (BlockPos cell : BlockPos.betweenClosed(BlockPos.containing(at.minX, at.minY, at.minZ), BlockPos.containing(at.maxX, at.maxY, at.maxZ))) {
					VoxelShape part = within(at, cell);
					if (!part.isEmpty()) {
						cells.merge(cell.immutable(), part, Shapes::or);
					}
				}
			}
			return Map.copyOf(cells);
		});
	}

	/** The block that it all happens in, from one that it only reaches into. @return null if there isn't one any more */
	public BlockPos core(Direction facing, BlockGetter level, BlockPos pos, BlockState core) {
		for (BlockPos cell : cells(facing).keySet()) {
			if (!cell.equals(BlockPos.ZERO) && level.getBlockState(pos.subtract(cell)) == core) {
				return pos.subtract(cell);
			}
		}
		return null;
	}

	/** Takes up every block that it reaches into, as long as there is nothing there already. */
	public void fill(Level level, BlockPos core, Direction facing, BlockState part) {
		for (BlockPos cell : cells(facing).keySet()) {
			if (!cell.equals(BlockPos.ZERO) && level.getBlockState(core.offset(cell)).isAir()) {
				level.setBlock(core.offset(cell), part, Block.UPDATE_CLIENTS);
			}
		}
	}

	/** And gives them up again. */
	public void clear(Level level, BlockPos core, Direction facing, BlockState part) {
		for (BlockPos cell : cells(facing).keySet()) {
			if (!cell.equals(BlockPos.ZERO) && level.getBlockState(core.offset(cell)) == part) {
				level.setBlock(core.offset(cell), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
			}
		}
	}

	public VoxelShape at(Direction facing, BlockPos offset) {
		return cells(facing).getOrDefault(offset, Shapes.empty());
	}
}
