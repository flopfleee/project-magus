package flopfleee.projectmagus.gloam;

import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.entity.DuskMob;
import flopfleee.projectmagus.entity.MagusEntities;
import flopfleee.projectmagus.net.FxKind;
import flopfleee.projectmagus.net.MagusNetworking;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.phys.Vec3;

/** They were hers, and nobody has told them that they can stop. There is a horn first, so it is always somebody's own fault. */
public final class Hunt {
	/** Between the horn, and anybody turning up. */
	public static final int HORN = 160;
	/** After one, they leave somebody alone for a bit. */
	private static final int REST = 20 * 60 * 3;

	private static final class Chase {
		final List<DuskMob> riders = new ArrayList<>();
		int ticks;
		int calm;
	}

	private static final Map<UUID, Chase> ALL = new HashMap<>();
	private static final Map<UUID, Long> RESTED = new HashMap<>();

	private Hunt() {
	}

	static void init() {
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			ALL.clear();
			RESTED.clear();
		});
	}

	public static boolean on(ServerPlayer player) {
		return ALL.containsKey(player.getUUID());
	}

	static void lost(ServerPlayer player) {
		Chase chase = ALL.remove(player.getUUID());
		if (chase != null) {
			chase.riders.forEach(Entity::discard);
			RESTED.put(player.getUUID(), player.level().getGameTime());
		}
	}

	/** Blows the horn, whatever they have or haven't done. */
	public static void call(ServerLevel level, ServerPlayer player) {
		if (on(player)) {
			return;
		}
		ALL.put(player.getUUID(), new Chase());
		Gloam.stir(player, Gloam.SEEN);
		MagusSounds.play(level, player.position().add(Vec3.directionFromRotation(0, player.getYRot() + 140).scale(40)), MagusSounds.HUNT_HORN, 8, 1);
		player.sendOverlayMessage(Component.translatable("hint.projectmagus.hunt.horn").withColor(0xFF9AA8));
	}

	static void tick(ServerLevel level, ServerPlayer player) {
		Chase chase = ALL.get(player.getUUID());
		if (chase == null) {
			if (!player.isCreative() && level.getDifficulty() != net.minecraft.world.Difficulty.PEACEFUL && Gloam.notice(player) >= Gloam.SEEN && level.getGameTime() - RESTED.getOrDefault(player.getUUID(), -100000L) > REST) {
				call(level, player);
			}
			return;
		}
		chase.ticks++;
		// Hiding before they get here is the best time to do it.
		if (chase.ticks < HORN) {
			return;
		}
		if (chase.ticks == HORN) {
			if (Gloam.notice(player) < 25) {
				ALL.remove(player.getUUID());
				RESTED.put(player.getUUID(), level.getGameTime());
				player.sendOverlayMessage(Component.translatable("hint.projectmagus.hunt.passed").withColor(0xB8C8FF));
				return;
			}
			ride(level, player, chase);
			return;
		}
		chase.riders.removeIf(rider -> !rider.isAlive() || rider.isRemoved());
		boolean leader = chase.riders.stream().anyMatch(rider -> rider.kind == DuskMob.Kind.HUNTSMAN);
		chase.calm = Gloam.notice(player) < 12 ? chase.calm + 1 : 0;
		for (DuskMob rider : chase.riders) {
			if (rider.getTarget() == null && chase.calm == 0) {
				rider.setTarget(player);
			}
		}
		if (chase.calm > 60 || Gloam.safe(player) || chase.ticks > 20 * 150) {
			for (DuskMob rider : chase.riders) {
				MagusNetworking.effect(level, FxKind.GLOAM, null, rider.position(), Vec3.ZERO, 6);
				rider.discard();
			}
			ALL.remove(player.getUUID());
			RESTED.put(player.getUUID(), level.getGameTime());
			player.sendOverlayMessage(Component.translatable("hint.projectmagus.hunt.lost").withColor(0xB8C8FF));
		} else if (!leader) {
			// Without somebody to ride behind, they are only dogs.
			ALL.remove(player.getUUID());
			RESTED.put(player.getUUID(), level.getGameTime());
			Gloam.stir(player, -60);
			player.sendOverlayMessage(Component.translatable("hint.projectmagus.hunt.won").withColor(0xFFE0A0));
		}
	}

	private static void ride(ServerLevel level, ServerPlayer player, Chase chase) {
		float a = (player.getYRot() + 180) * Mth.DEG_TO_RAD;
		for (int i = 0; i < 24 && chase.riders.size() < 4; i++) {
			float b = a + (level.getRandom().nextFloat() - 0.5F) * (0.8F + i * 0.2F);
			double far = 20 + level.getRandom().nextFloat() * 8;
			BlockPos at = Gloam.footing(level, Mth.floor(player.getX() - Mth.sin(b) * far), Mth.floor(player.getZ() + Mth.cos(b) * far));
			if (at == null) {
				continue;
			}
			DuskMob rider = (chase.riders.isEmpty() ? MagusEntities.HUNTSMAN : MagusEntities.DUSK_HOUND).create(level, EntitySpawnReason.EVENT);
			rider.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, player.getYRot(), 0);
			if (!level.noCollision(rider)) {
				continue;
			}
			rider.setTarget(player);
			level.addFreshEntity(rider);
			MagusNetworking.effect(level, FxKind.GLOAM, rider, rider.position(), Vec3.ZERO, 6);
			chase.riders.add(rider);
		}
		if (chase.riders.isEmpty()) {
			ALL.remove(player.getUUID());
			return;
		}
		player.sendOverlayMessage(Component.translatable("hint.projectmagus.hunt.rides").withColor(0xFF7A8A));
	}
}
