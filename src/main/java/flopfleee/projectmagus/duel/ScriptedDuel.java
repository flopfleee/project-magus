package flopfleee.projectmagus.duel;

import flopfleee.projectmagus.magic.CasterState;
import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.magic.SpellActions;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.net.MagusNetworking;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.phys.Vec3;

/**
 * The showpiece fight, beat by beat. Only the timing is scripted: every spell is cast through the same engine players
 * use, so the wall really stops the souls and the shield really drinks the bolt.
 *
 * <pre>
 *  1. Player 1 raises a swarm of souls.          2. Player 2 throws up a wall of skulls, which eats them.
 *  3. Player 1 leaps and calls down lightning.   4. Player 2 raises a shield overhead, which drinks it.
 *  5. Player 1 steps through a rift behind Player 2 and lands a dropkick.
 * </pre>
 */
public class ScriptedDuel implements DuelManager.Bout {
	public static final int SOULS = 40;
	public static final int WALL = 63;
	public static final int SKY = 122;
	public static final int AEGIS = 150;
	public static final int KICK = 164;
	public static final int LENGTH = 262;

	private final ServerLevel level;
	private final LivingEntity first;
	private final LivingEntity second;
	private final List<ServerPlayer> viewers;
	private final boolean spawned;
	private int time;

	private ScriptedDuel(ServerLevel level, LivingEntity first, LivingEntity second, List<ServerPlayer> viewers, boolean spawned) {
		this.level = level;
		this.first = first;
		this.second = second;
		this.viewers = viewers;
		this.spawned = spawned;
	}

	/** Two stand-ins fight in front of whoever ran the command. */
	public static ScriptedDuel demo(ServerPlayer viewer, boolean cinematic) {
		ServerLevel level = viewer.level();
		DuelManager.stopWatchedBy(viewer);
		Vec3 forward = Vec3.directionFromRotation(0, viewer.getYRot());
		Vec3 side = forward.cross(new Vec3(0, 1, 0));
		Vec3 centre = viewer.position().add(forward.scale(9));
		Vec3 a = SpellActions.ground(level, centre.add(side.scale(-5.5)), 6);
		Vec3 b = SpellActions.ground(level, centre.add(side.scale(5.5)), 6);
		LivingEntity first = DuelManager.spawnMage(level, a, 0, "storm_caller", Component.literal("Player 1"));
		LivingEntity second = DuelManager.spawnMage(level, b, 0, "bone_warden", Component.literal("Player 2"));
		return begin(level, first, second, cinematic ? List.of(viewer) : List.of(), true);
	}

	/** Two real players are walked through the same fight. */
	public static ScriptedDuel withPlayers(ServerPlayer first, ServerPlayer second, List<ServerPlayer> viewers) {
		return begin(first.level(), first, second, viewers, false);
	}

	/** Starts the fight between any two mages. */
	public static ScriptedDuel begin(ServerLevel level, LivingEntity first, LivingEntity second, List<ServerPlayer> viewers, boolean spawned) {
		DuelManager.stopInvolving(first);
		DuelManager.stopInvolving(second);
		ScriptedDuel duel = new ScriptedDuel(level, first, second, viewers, spawned);
		CasterState one = SpellEngine.state(first);
		CasterState two = SpellEngine.state(second);
		one.forcedTarget = second;
		two.forcedTarget = first;
		one.freeCasting = two.freeCasting = true;
		Vec3 line = second.position().subtract(first.position());
		Vec3 centre = first.position().add(line.scale(0.5));
		float yaw = (float) Math.toDegrees(Math.atan2(line.z, line.x));
		for (ServerPlayer viewer : viewers) {
			MagusNetworking.send(viewer, new MagusNetworking.Cinematic(true, true, first.getId(), second.getId(), centre, yaw));
		}
		DuelManager.add(duel);
		return duel;
	}

	public LivingEntity first() {
		return first;
	}

	public LivingEntity second() {
		return second;
	}

	@Override
	public boolean tick() {
		if (first.isRemoved() || second.isRemoved() || !first.isAlive() || !second.isAlive() || first.level() != second.level()) {
			return false;
		}
		// They keep eye contact until the kick, when Player 2 is caught looking the wrong way.
		if (time < KICK) {
			DuelManager.face(first, second.getEyePosition());
			DuelManager.face(second, time > AEGIS ? first.getEyePosition().multiply(1, 0, 1).add(0, second.getEyeY() + 1.5, 0) : first.getEyePosition());
		}
		switch (time) {
			case 4 -> {
				MagusNetworking.animate(first, "stance");
				MagusNetworking.animate(second, "stance");
			}
			case SOULS -> SpellEngine.tryCast(first, Spell.SOUL_SWARM, Vec3.ZERO);
			case WALL -> SpellEngine.tryCast(second, Spell.OSSUARY_WALL, Vec3.ZERO);
			case SKY -> SpellEngine.tryCast(first, Spell.SKYBREAKER, Vec3.ZERO);
			case AEGIS -> SpellEngine.tryCast(second, Spell.ZENITH_AEGIS, Vec3.ZERO);
			case KICK -> SpellEngine.tryCast(first, Spell.RIFT_STRIKE, Vec3.ZERO);
			case KICK + 38 -> MagusNetworking.animate(first, "victory");
			default -> {
			}
		}
		return ++time < LENGTH;
	}

	@Override
	public void finish() {
		for (LivingEntity duelist : List.of(first, second)) {
			CasterState state = SpellEngine.state(duelist);
			state.forcedTarget = null;
			state.freeCasting = false;
			if (spawned && duelist instanceof Mannequin) {
				duelist.discard();
			} else {
				MagusNetworking.animate(duelist, "");
			}
		}
		for (ServerPlayer viewer : viewers) {
			if (!viewer.isRemoved()) {
				MagusNetworking.send(viewer, new MagusNetworking.Cinematic(false, true, -1, -1, Vec3.ZERO, 0));
			}
		}
	}

	@Override
	public boolean watchedBy(ServerPlayer player) {
		return viewers.contains(player);
	}

	@Override
	public boolean involves(LivingEntity entity) {
		return entity == first || entity == second;
	}
}
