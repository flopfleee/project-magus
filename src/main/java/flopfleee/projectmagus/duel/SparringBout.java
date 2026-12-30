package flopfleee.projectmagus.duel;

import flopfleee.projectmagus.magic.CasterState;
import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.magic.SpellActions;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.magic.Strikes;
import java.util.Random;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.phys.Vec3;

/** A mage to practise against. Either plays Player 1's half of the showpiece fight on a loop, or fights freely. */
public class SparringBout implements DuelManager.Bout {
	private static final double LEASH = 40;

	private final ServerLevel level;
	private final Mannequin rival;
	private final ServerPlayer player;
	/** Null when it is just playing its half of the showpiece. */
	private final Difficulty difficulty;
	private final MageMind mind;
	private int time;

	private SparringBout(ServerLevel level, Mannequin rival, ServerPlayer player, Difficulty difficulty) {
		this.level = level;
		this.rival = rival;
		this.player = player;
		this.difficulty = difficulty;
		this.mind = difficulty == null ? null : new MageMind(rival, player, difficulty.book(new Random(level.getRandom().nextLong())), difficulty, null, 0);
	}

	/** @param difficulty how hard the rival fights, or null for the scripted half of the showpiece */
	public static void begin(ServerPlayer player, Difficulty difficulty) {
		DuelManager.stopInvolving(player);
		ServerLevel level = player.level();
		Vec3 at = SpellActions.ground(level, player.position().add(Vec3.directionFromRotation(0, player.getYRot()).scale(11)), 6);
		Mannequin rival = DuelManager.spawnMage(level, at, player.getYRot() + 180, "storm_caller", Component.translatable("entity.projectmagus.rival"));
		CasterState state = SpellEngine.state(rival);
		state.forcedTarget = player;
		state.freeCasting = difficulty == null;
		DuelManager.add(new SparringBout(level, rival, player, difficulty));
	}

	@Override
	public boolean tick() {
		if (difficulty != null && !rival.isAlive() && player.isAlive() && !player.isRemoved()) {
			player.sendSystemMessage(Component.translatable("commands.projectmagus.spar.won." + difficulty.id()));
			return false;
		}
		if (rival.isRemoved() || !rival.isAlive() || player.isRemoved() || !player.isAlive() || player.level() != level || player.distanceTo(rival) > LEASH) {
			return false;
		}
		if (mind != null) {
			mind.tick();
			return true;
		}
		CasterState state = SpellEngine.state(rival);
		if (state.casting != Spell.RIFT_STRIKE || state.inWindup()) {
			DuelManager.face(rival, player.getEyePosition());
		}
		int beat = ++time % 260;
		if (beat == 40) {
			SpellEngine.tryCast(rival, Spell.SOUL_SWARM, Vec3.ZERO);
		} else if (beat == 125) {
			SpellEngine.tryCast(rival, Spell.SKYBREAKER, Vec3.ZERO);
		} else if (beat == 167) {
			SpellEngine.tryCast(rival, Spell.RIFT_STRIKE, Vec3.ZERO);
		}
		return true;
	}

	/** The rival reads the player's tells just as the player reads the rival's, and gets it wrong now and then. */
	@Override
	public void onCast(CasterState state) {
		if (mind != null && state.caster == player) {
			mind.onFoeCast(state);
		}
	}

	@Override
	public void onStrike(CasterState state, Strikes.Kind kind) {
		if (mind != null && state.caster == player) {
			mind.onFoeStrike(kind);
		}
	}

	@Override
	public void finish() {
		if (!rival.isRemoved() && rival.isAlive()) {
			rival.discard();
		}
	}

	@Override
	public boolean involves(LivingEntity entity) {
		return entity == rival || entity == player;
	}
}
