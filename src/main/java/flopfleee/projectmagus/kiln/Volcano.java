package flopfleee.projectmagus.kiln;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * One of the places where whatever is under the Kiln comes up through it.
 *
 * @param x middle of it
 * @param z middle of it
 * @param base how high the ground is that it stands on
 * @param angle which way its streams go, and for the great one which way the stairs do
 */
public record Volcano(Size size, State state, int x, int z, int base, float angle) {
	public enum Size {
		SMALL(30, 24, 6), MIDDLING(50, 42, 11), GREAT(76, 66, 18),
		/** There is only one of these. It is a good deal wider than it is tall, and somebody is sitting in it. */
		MOULD(96, 0, 36);

		public final int wide;
		public final int tall;
		/** How wide the hole in the top is. */
		public final int mouth;

		Size(int wide, int tall, int mouth) {
			this.wide = wide;
			this.tall = tall;
			this.mouth = mouth;
		}
	}

	public enum State {
		/** Cold right through, and never going to do anything again. */
		EXTINCT,
		/** It has a lid on. That isn't the same thing. */
		DORMANT,
		/** Every few minutes. */
		ACTIVE
	}

	/** The floor of the great one, which is where he is, and the top of the wall round it. */
	public static final int ARENA = 97, WALL = 113, ARENA_WIDE = 31;

	public int rim() {
		return size == Size.MOULD ? WALL : base + size.tall;
	}

	/** Where things come out of it. */
	public Vec3 vent() {
		return new Vec3(x + 0.5, state == State.EXTINCT ? rim() : rim() - 4, z + 0.5);
	}

	public double from(double px, double pz) {
		return Math.hypot(px - x - 0.5, pz - z - 0.5);
	}

	public Vec3 ahead() {
		return new Vec3(Math.cos(angle), 0, Math.sin(angle));
	}

	public BlockPos centre() {
		return new BlockPos(x, size == Size.MOULD ? ARENA : rim(), z);
	}

	/** How high the floor of it is, if it has one. */
	int bowl() {
		return switch (state) {
			case EXTINCT -> base + size.tall / 2;
			case DORMANT -> rim() - 7;
			case ACTIVE -> rim() - 13;
		};
	}

	/** How high the metal comes up inside. */
	int brim() {
		return state == State.ACTIVE ? rim() - 4 : -1;
	}

	/** The lie of the land with this standing on it. @param raw what it would have been. @param lumps from -1 to 1, so that no two sides are the same */
	double height(double r, double raw, double lumps) {
		if (r >= size.wide) {
			return raw;
		}
		double out = r + lumps * size.wide * 0.05;
		if (size == Size.MOULD) {
			if (r < ARENA_WIDE) {
				return ARENA - 1;
			}
			if (r < size.mouth) {
				// The inside of the wall, in steps.
				return Mth.lerp((r - ARENA_WIDE) / (size.mouth - ARENA_WIDE), ARENA + 3, WALL + lumps * 4);
			}
			double k = Mth.clamp((size.wide - out) / (size.wide - size.mouth), 0, 1);
			double cone = Mth.lerp(Math.pow(k, 1.25), raw, WALL + lumps * 4);
			return Math.max(cone, k > 0.5 ? cone : raw);
		}
		double mouth = size.mouth + lumps * 1.5;
		if (r < mouth) {
			double k = r / mouth;
			return Mth.lerp(k * k * k, bowl(), rim() - 1);
		}
		double k = Mth.clamp((size.wide - out) / (size.wide - mouth), 0, 1);
		// Steeper the further up it goes, and with gullies down it.
		double cone = Mth.lerp(Math.pow(k, 1.45), raw, rim() + lumps * 2);
		return cone - Math.max(0, Math.abs(lumps) - 0.4) * 6 * k * (1 - k);
	}

	/** Whether metal has run down here. @return 2 in the middle of a stream, 1 at the edge of it, or 0 */
	int stream(double px, double pz, double r, double wander) {
		if (state != State.ACTIVE || r < size.mouth - 1 || r > size.wide * 0.94) {
			return 0;
		}
		double turn = Math.atan2(pz - z, px - x) - angle + wander * 0.16;
		int many = size == Size.SMALL ? 2 : size == Size.MIDDLING ? 3 : 5;
		double at = turn / (Math.PI * 2) * many;
		double off = Math.abs(at - Math.round(at)) / many * Math.PI * 2 * r;
		double wide = (size == Size.GREAT ? 2.3 : 1.5) * (1.15 - 0.6 * r / size.wide);
		return off < wide ? 2 : off < wide + 1.3 ? 1 : 0;
	}
}
