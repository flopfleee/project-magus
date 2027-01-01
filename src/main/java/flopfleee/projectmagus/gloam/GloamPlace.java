package flopfleee.projectmagus.gloam;

import flopfleee.projectmagus.ProjectMagus;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.Vec3;

/** Somewhere in the Gloaming that somebody, or something, has made a home in. */
public record GloamPlace(Kind kind, int x, int z, int floor, int turn) {
	/** Who is usually in. 0 to 2 are the Hushed, by rank. 3 is a dusk hound, 4 a nightmare, 5 a moth. */
	public record Spot(int who, int u, int up, int v) {
	}

	public enum Kind {
		/** Inside of a dead tree, with a door on. There is always a map in it. */
		HOLLOW(13, new Spot(0, 2, 0, 9)),
		CAMP(13, new Spot(0, 3, 0, 3), new Spot(0, -4, 0, 2), new Spot(1, 0, 0, 7), new Spot(1, 4, 0, -2)),
		/** Nobody put them there, as far as anybody will say. */
		STONES(13, new Spot(4, 0, 0, 4), new Spot(4, 5, 0, -3)),
		/** It belonged to somebody before it belonged to Vayle. */
		RUIN(14, new Spot(3, 2, 1, 2), new Spot(3, -2, 1, 2), new Spot(3, 0, 1, -4), new Spot(4, 0, 1, -6)),
		SHRINE(12, new Spot(2, 0, 1, 2), new Spot(0, 3, 0, 9)),
		NEST(13, new Spot(5, 0, 3, 3), new Spot(5, 5, 4, -3), new Spot(5, -5, 4, -2)),
		/** Up where nothing can smell them. */
		VILLAGE(28, new Spot(0, 2, 15, 4), new Spot(0, -3, 15, 3), new Spot(1, 0, 15, 15), new Spot(1, 13, 15, 5), new Spot(2, 0, 15, -4), new Spot(1, 3, 0, 10));

		public final int wide;
		public final List<Spot> folk;
		public final ResourceKey<LootTable> loot;

		Kind(int wide, Spot... folk) {
			this.wide = wide;
			this.folk = List.of(folk);
			loot = ResourceKey.create(Registries.LOOT_TABLE, ProjectMagus.id("chests/gloam_" + name().toLowerCase(java.util.Locale.ROOT)));
		}
	}

	BlockState at(int wx, int y, int wz) {
		int dx = wx - x, dz = wz - z, up = y - floor;
		if (up < -6 || up > 46) {
			return null;
		}
		int u = turn == 0 ? dx : turn == 1 ? dz : turn == 2 ? -dx : -dz;
		int v = turn == 0 ? dz : turn == 1 ? -dx : turn == 2 ? -dz : dx;
		BlockState state = switch (kind) {
			case HOLLOW -> GloamSteads.hollow(u, up, v, wx, wz);
			case CAMP -> GloamSteads.camp(u, up, v, wx, wz);
			case STONES -> GloamSteads.stones(u, up, v, wx, wz);
			case RUIN -> GloamSteads.ruin(u, up, v, wx, wz);
			case SHRINE -> GloamSteads.shrine(u, up, v, wx, wz);
			case NEST -> GloamSteads.nest(u, up, v, wx, wz);
			case VILLAGE -> GloamSteads.village(u, up, v, wx, wz);
		};
		return state == null ? null : state.rotate(Rotation.values()[turn]);
	}

	public Vec3 spot(int u, int up, int v) {
		int dx = turn == 0 ? u : turn == 1 ? -v : turn == 2 ? -u : v;
		int dz = turn == 0 ? v : turn == 1 ? u : turn == 2 ? -v : -u;
		return new Vec3(x + dx + 0.5, floor + up, z + dz + 0.5);
	}
}
