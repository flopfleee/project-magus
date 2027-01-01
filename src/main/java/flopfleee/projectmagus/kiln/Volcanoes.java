package flopfleee.projectmagus.kiln;

import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.ProjectMagus;
import flopfleee.projectmagus.entity.KilnBeast;
import flopfleee.projectmagus.entity.KilnMob;
import flopfleee.projectmagus.net.FxKind;
import flopfleee.projectmagus.net.MagusNetworking;
import flopfleee.projectmagus.ritual.MagusBlocks;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** What the volcanoes are up to. Only the ones that somebody is near enough to see bother doing anything. */
public final class Volcanoes {
	public enum Mood { QUIET, RUMBLING, ERUPTING }

	/** What {@link FxKind#KILN} is showing. */
	public static final int FX_BOMB = 10, FX_BOMB_BIG = 11, FX_LANDED = 12, FX_SMOKE = 13, FX_RUMBLE = 14, FX_ERUPTION = 15;
	public static final int SIGHT = 300;
	public static final int WARNING = 280;
	public static final float GRAVITY = 0.05F;
	private static final ResourceKey<DamageType> BOMB = ResourceKey.create(Registries.DAMAGE_TYPE, ProjectMagus.id("lava_bomb"));

	private static final class Sleeper {
		Mood mood = Mood.QUIET;
		int left;

		Sleeper(int left) {
			this.left = left;
		}
	}

	private record Bomb(Vec3 to, int lands, boolean big, boolean gift) {
	}

	/** Something that hasn't cooled down yet. */
	private record Hot(BlockPos pos, long until) {
	}

	private static final Map<Volcano, Sleeper> ALL = new HashMap<>();
	private static final List<Bomb> BOMBS = new ArrayList<>();
	private static final List<Hot> HOT = new ArrayList<>();

	private Volcanoes() {
	}

	static void clear() {
		ALL.clear();
		BOMBS.clear();
		HOT.clear();
	}

	public static Mood mood(Volcano volcano) {
		Sleeper sleeper = ALL.get(volcano);
		return sleeper == null ? Mood.QUIET : sleeper.mood;
	}

	/** How long until it thinks about it again. */
	private static int rest(Volcano volcano, RandomSource random) {
		return switch (volcano.state()) {
			case ACTIVE -> 20 * (150 + random.nextInt(210));
			case DORMANT -> 20 * (900 + random.nextInt(900));
			case EXTINCT -> Integer.MAX_VALUE;
		};
	}

	/** Wakes one of them. @return whether there is anything in there to wake */
	public static boolean wake(ServerLevel level, Volcano volcano, boolean now) {
		if (volcano.state() == Volcano.State.EXTINCT) {
			return false;
		}
		Sleeper sleeper = ALL.computeIfAbsent(volcano, v -> new Sleeper(0));
		sleeper.mood = now ? Mood.ERUPTING : Mood.RUMBLING;
		sleeper.left = now ? lasts(volcano) : WARNING;
		return true;
	}

	/** Puts one back to sleep. */
	public static void settle(ServerLevel level, Volcano volcano) {
		Sleeper sleeper = ALL.get(volcano);
		if (sleeper != null) {
			sleeper.mood = Mood.QUIET;
			sleeper.left = rest(volcano, level.getRandom());
		}
	}

	private static int lasts(Volcano volcano) {
		return 20 * switch (volcano.size()) {
			case SMALL -> 22;
			case MIDDLING -> 32;
			default -> 45;
		};
	}

	static void tick(ServerLevel level, KilnGenerator ground) {
		long now = level.getGameTime();
		BOMBS.removeIf(bomb -> {
			if (level.getGameTime() < bomb.lands) {
				return false;
			}
			land(level, ground, bomb);
			return true;
		});
		if (now % 20 == 0) {
			HOT.removeIf(hot -> {
				if (now < hot.until || !level.isLoaded(hot.pos)) {
					return false;
				}
				if (level.getBlockState(hot.pos).is(Blocks.MAGMA_BLOCK)) {
					level.setBlockAndUpdate(hot.pos, Blocks.BLACKSTONE.defaultBlockState());
				}
				return true;
			});
		}
		if (now % 2 != 0) {
			return;
		}
		Set<Volcano> seen = new HashSet<>();
		for (ServerPlayer player : level.players()) {
			seen.addAll(ground.volcanoes(player.getBlockX(), player.getBlockZ(), 260));
		}
		for (Volcano volcano : seen) {
			if (volcano.state() != Volcano.State.EXTINCT) {
				step(level, volcano, ALL.computeIfAbsent(volcano, v -> new Sleeper(rest(v, level.getRandom()) / 2)), now);
			}
		}
	}

	private static void step(ServerLevel level, Volcano volcano, Sleeper sleeper, long now) {
		RandomSource random = level.getRandom();
		sleeper.left -= 2;
		Vec3 vent = volcano.vent();
		float size = volcano.size().wide;
		switch (sleeper.mood) {
			case QUIET -> {
				if (now % 40 == 0) {
					show(level, vent, new Vec3(size, volcano.state() == Volcano.State.ACTIVE ? 1 : 0, 0), FX_SMOKE);
				}
				// The great one only ever wakes for him.
				if (sleeper.left <= 0) {
					if (volcano.size() == Volcano.Size.MOULD) {
						sleeper.left = rest(volcano, random);
						return;
					}
					sleeper.mood = Mood.RUMBLING;
					sleeper.left = WARNING;
					for (ServerPlayer player : level.players()) {
						if (volcano.from(player.getX(), player.getZ()) < size * 2 + 30) {
							player.sendOverlayMessage(Component.translatable("hint.projectmagus.volcano").withColor(0xFF8A3C));
						}
					}
				}
			}
			case RUMBLING -> {
				if (now % 20 == 0) {
					show(level, vent, new Vec3(size, 1 - (float) sleeper.left / WARNING, 0), FX_RUMBLE);
				}
				if (now % 70 == 0) {
					sound(level, vent, MagusSounds.VOLCANO_RUMBLE, 7, 0.85F + random.nextFloat() * 0.2F);
				}
				if (sleeper.left <= 0) {
					sleeper.mood = Mood.ERUPTING;
					sleeper.left = lasts(volcano);
					sound(level, vent, MagusSounds.VOLCANO_ERUPT, 12, 1);
				}
			}
			case ERUPTING -> {
				if (now % 10 == 0) {
					show(level, vent, new Vec3(size, 1, now % 120 == 0 ? 1 : 0), FX_ERUPTION);
				}
				if (now % 60 == 0) {
					sound(level, vent, MagusSounds.VOLCANO_RUMBLE, 9, 1.1F);
				}
				if (volcano.size() != Volcano.Size.MOULD && random.nextFloat() < switch (volcano.size()) {
					case SMALL -> 0.12F;
					case MIDDLING -> 0.2F;
					default -> 0.34F;
				}) {
					lob(level, volcano);
				}
				if (sleeper.left <= 0) {
					sleeper.mood = Mood.QUIET;
					sleeper.left = rest(volcano, random);
				}
			}
		}
	}

	/** Mostly anywhere, and now and then somewhere near somebody. */
	private static void lob(ServerLevel level, Volcano volcano) {
		RandomSource random = level.getRandom();
		double wide = volcano.size().wide;
		double x, z;
		List<ServerPlayer> near = level.players().stream().filter(p -> !p.isSpectator() && volcano.from(p.getX(), p.getZ()) < wide * 1.7 + 20).toList();
		if (!near.isEmpty() && random.nextFloat() < 0.35F) {
			ServerPlayer player = near.get(random.nextInt(near.size()));
			x = player.getX() + random.triangle(0, 9);
			z = player.getZ() + random.triangle(0, 9);
		} else {
			double a = random.nextDouble() * Math.PI * 2, r = volcano.size().mouth + 4 + random.nextDouble() * wide * 1.25;
			x = volcano.x() + Math.cos(a) * r;
			z = volcano.z() + Math.sin(a) * r;
		}
		lob(level, volcano.vent(), x, z, volcano.size().ordinal() > 0 && random.nextFloat() < 0.35F, random.nextFloat() < 0.2F);
	}

	/** How long one is in the air for, which both sides work out for themselves. */
	public static int flight(Vec3 way) {
		return 46 + (int) Math.min(44, way.horizontalDistance() * 0.45);
	}

	/** Throws one, and shows everybody where it is going to come down. */
	public static void lob(ServerLevel level, Vec3 from, double x, double z, boolean big, boolean gift) {
		BlockPos at = BlockPos.containing(x, 0, z);
		if (!level.isLoaded(at)) {
			return;
		}
		Vec3 to = new Vec3(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.getX(), at.getZ()), z);
		Vec3 way = to.subtract(from);
		BOMBS.add(new Bomb(to, (int) level.getGameTime() + flight(way), big, gift));
		show(level, from, way, big ? FX_BOMB_BIG : FX_BOMB);
		sound(level, to, MagusSounds.LAVA_BOMB, 1.6F, big ? 0.8F : 1.05F);
	}

	public static double reach(boolean big) {
		return big ? 3.8 : 2.5;
	}

	private static void land(ServerLevel level, KilnGenerator ground, Bomb bomb) {
		show(level, bomb.to, new Vec3(bomb.big ? 1 : 0, 0, 0), FX_LANDED);
		sound(level, bomb.to, MagusSounds.BOMB_LAND, bomb.big ? 3 : 2, bomb.big ? 0.8F : 1.1F);
		double reach = reach(bomb.big);
		var source = level.damageSources().source(BOMB);
		for (LivingEntity near : level.getEntitiesOfClass(LivingEntity.class, new AABB(bomb.to, bomb.to).inflate(reach, 2.5, reach), e -> !(e instanceof KilnMob) && !(e instanceof KilnBeast) && !(e instanceof flopfleee.projectmagus.entity.CinderMage) && !(e instanceof flopfleee.projectmagus.magic.Titan))) {
			Vec3 out = near.position().subtract(bomb.to);
			if (out.horizontalDistance() > reach) {
				continue;
			}
			if (near.hurtServer(level, source, (bomb.big ? 11 : 7) * (float) Mth.clamp(1.3 - out.horizontalDistance() / reach, 0.4, 1))) {
				near.igniteForSeconds(3);
				Vec3 push = out.multiply(1, 0, 1).lengthSqr() < 0.01 ? Vec3.ZERO : out.multiply(1, 0, 1).normalize().scale(0.6);
				flopfleee.projectmagus.magic.SpellEngine.impulse(near, near.getDeltaMovement().add(push.x, 0.4, push.z));
			}
		}
		BlockPos middle = BlockPos.containing(bomb.to);
		if (Kiln.hers(level, middle) || ground.near(middle.getX(), middle.getZ()) instanceof KilnPlace place && Math.hypot(place.x() - middle.getX(), place.z() - middle.getZ()) < KilnPlace.WIDE + 4) {
			return;
		}
		// It sits there and glows for a minute. Once in a while there is something worth having in the middle of it.
		for (int i = 0; i < (bomb.big ? 7 : 4); i++) {
			BlockPos at = i == 0 ? middle : middle.offset(level.getRandom().nextInt(3) - 1, 0, level.getRandom().nextInt(3) - 1);
			BlockState there = level.getBlockState(at);
			if (!there.canBeReplaced() || !there.getFluidState().isEmpty() || !level.getBlockState(at.below()).isSolid()) {
				continue;
			}
			if (i == 0 && bomb.gift) {
				level.setBlockAndUpdate(at, MagusBlocks.KILNSTEEL_ORE.defaultBlockState());
			} else if (i < (bomb.big ? 5 : 3)) {
				level.setBlockAndUpdate(at, Blocks.MAGMA_BLOCK.defaultBlockState());
				HOT.add(new Hot(at, level.getGameTime() + 20 * (40 + level.getRandom().nextInt(40))));
			} else if (Blocks.FIRE.defaultBlockState().canSurvive(level, at)) {
				level.setBlockAndUpdate(at, Blocks.FIRE.defaultBlockState());
			}
		}
	}

	/** These can be seen and heard from a good deal further off than most things. */
	public static void show(ServerLevel level, Vec3 at, Vec3 more, int what) {
		MagusNetworking.effectFor(level, FxKind.KILN, at, more, what, SIGHT);
	}

	private static void sound(ServerLevel level, Vec3 at, net.minecraft.sounds.SoundEvent sound, float volume, float pitch) {
		MagusSounds.play(level, at, sound, volume, pitch);
	}
}
