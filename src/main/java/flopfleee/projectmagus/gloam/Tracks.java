package flopfleee.projectmagus.gloam;

import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.entity.GloamBeast;
import flopfleee.projectmagus.entity.MagusEntities;
import flopfleee.projectmagus.net.FxKind;
import flopfleee.projectmagus.net.MagusNetworking;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Harts don't stand about where anybody can see them. They do leave footprints. */
public final class Tracks {
	private static final int STEPS = 6, FAR = 15, EVERY = 20 * 50;

	private static final class Trail {
		final List<Vec3> points = new ArrayList<>();
		int reached;
		long began;
	}

	private static final Map<UUID, Trail> ALL = new HashMap<>();
	private static final Map<UUID, Long> NEXT = new HashMap<>();

	private Tracks() {
	}

	static void tick(ServerLevel level) {
		long now = level.getGameTime();
		if (now % 10 != 0) {
			return;
		}
		ALL.keySet().removeIf(id -> level.getPlayerByUUID(id) == null);
		for (ServerPlayer player : Gloam.awake(level)) {
			Trail trail = ALL.get(player.getUUID());
			if (trail == null) {
				long next = NEXT.computeIfAbsent(player.getUUID(), id -> now + 20 * 20);
				if (now >= next && !Hunt.on(player) && !Gloam.quiet(player.getX(), player.getZ()) && level.getEntitiesOfClass(GloamBeast.class, player.getBoundingBox().inflate(60), beast -> beast.hart).isEmpty()) {
					begin(level, player);
				} else if (now >= next) {
					NEXT.put(player.getUUID(), now + 100);
				}
				continue;
			}
			follow(level, player, trail, now);
		}
	}

	/** Puts some down, starting somewhere that they are about to walk past. @return whether there was room */
	public static boolean begin(ServerLevel level, ServerPlayer player) {
		float way = (player.getYRot() + 90) * Mth.DEG_TO_RAD + (level.getRandom().nextFloat() - 0.5F) * 1.4F;
		Vec3 at = player.position().add(Mth.cos(way) * 7, 0, Mth.sin(way) * 7);
		Trail trail = new Trail();
		for (int i = 0; i < STEPS; i++) {
			BlockPos foot = null;
			for (int t = 0; t < 14 && foot == null; t++) {
				float turn = way + (level.getRandom().nextFloat() - 0.5F) * (0.9F + t * 0.25F);
				Vec3 to = i == 0 ? at.add(t % 4, 0, t / 4) : trail.points.getLast().add(Mth.cos(turn) * FAR, 0, Mth.sin(turn) * FAR);
				if (!Gloam.quiet(to.x, to.z)) {
					foot = Gloam.footing(level, Mth.floor(to.x), Mth.floor(to.z));
				}
				if (foot != null && i > 0) {
					way = turn;
				}
			}
			if (foot == null) {
				NEXT.put(player.getUUID(), level.getGameTime() + 200);
				return false;
			}
			trail.points.add(Vec3.atBottomCenterOf(foot));
		}
		trail.began = level.getGameTime();
		ALL.put(player.getUUID(), trail);
		player.sendOverlayMessage(Component.translatable("hint.projectmagus.tracks.fresh").withColor(0xE8D8B0));
		return true;
	}

	private static void follow(ServerLevel level, ServerPlayer player, Trail trail, long now) {
		if (now - trail.began > 20 * 60 * 4 || player.position().distanceTo(trail.points.get(trail.reached)) > 70) {
			end(player, now);
			return;
		}
		// They only show up a bit at a time, or it would just be a line on the ground.
		if (trail.reached + 1 < trail.points.size()) {
			Vec3 from = trail.points.get(trail.reached), to = trail.points.get(trail.reached + 1);
			if (now % 40 == 0) {
				MagusNetworking.effect(level, FxKind.GLOAM, player, from, to.subtract(from), 7);
			}
			if (player.position().subtract(to).horizontalDistance() < 5.5) {
				trail.reached++;
				MagusSounds.play(level, to, MagusSounds.TRACK_FOUND, 0.8F, 0.9F + 0.08F * trail.reached);
				if (trail.reached + 2 == trail.points.size()) {
					hart(level, trail.points.getLast());
					player.sendOverlayMessage(Component.translatable("hint.projectmagus.tracks.near").withColor(0xE8D8B0));
				}
			}
		} else {
			end(player, now);
		}
	}

	private static void end(ServerPlayer player, long now) {
		ALL.remove(player.getUUID());
		NEXT.put(player.getUUID(), now + EVERY);
	}

	private static void hart(ServerLevel level, Vec3 at) {
		GloamBeast hart = (GloamBeast) Gloam.spawn(level, MagusEntities.DUSK_HART, BlockPos.containing(at), 10);
		// There has to be one. Nobody follows footprints for the exercise.
		for (int i = 0; i < 40 && hart == null; i++) {
			BlockPos near = Gloam.footing(level, Mth.floor(at.x) + level.getRandom().nextInt(13) - 6, Mth.floor(at.z) + level.getRandom().nextInt(13) - 6);
			hart = near == null ? null : (GloamBeast) Gloam.spawn(level, MagusEntities.DUSK_HART, near, 10);
		}
		if (hart != null && level.getRandom().nextFloat() < 0.15F) {
			hart.whiten();
		}
	}

	/** For films and tests. */
	public static List<Vec3> of(ServerPlayer player) {
		Trail trail = ALL.get(player.getUUID());
		return trail == null ? List.of() : trail.points;
	}
}
