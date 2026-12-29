package flopfleee.projectmagus.duel;

import flopfleee.projectmagus.magic.CasterState;
import flopfleee.projectmagus.magic.Decoys;
import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.magic.SpellActions;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.magic.SpellKind;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.phys.Vec3;

/** A mage to practise against. Either plays Player 1's half of the showpiece fight on a loop, or fights freely. */
public class SparringBout implements DuelManager.Bout {
	private static final double LEASH = 40;

	private final ServerLevel level;
	private final Mannequin rival;
	private final ServerPlayer player;
	private final boolean scripted;
	private int time;
	private int nextAttack = 50;
	private Spell answer;
	private int answerIn = -1;
	private int strafe = 1;

	private SparringBout(ServerLevel level, Mannequin rival, ServerPlayer player, boolean scripted) {
		this.level = level;
		this.rival = rival;
		this.player = player;
		this.scripted = scripted;
	}

	public static void begin(ServerPlayer player, boolean scripted) {
		DuelManager.stopInvolving(player);
		ServerLevel level = player.level();
		Vec3 at = SpellActions.ground(level, player.position().add(Vec3.directionFromRotation(0, player.getYRot()).scale(11)), 6);
		Mannequin rival = DuelManager.spawnMage(level, at, player.getYRot() + 180, "storm_caller", Component.translatable("entity.projectmagus.rival"));
		CasterState state = SpellEngine.state(rival);
		state.forcedTarget = player;
		state.freeCasting = true;
		DuelManager.add(new SparringBout(level, rival, player, scripted));
	}

	@Override
	public boolean tick() {
		if (rival.isRemoved() || !rival.isAlive() || player.isRemoved() || !player.isAlive() || player.level() != level || player.distanceTo(rival) > LEASH) {
			return false;
		}
		time++;
		CasterState state = SpellEngine.state(rival);
		if (state.casting != Spell.RIFT_STRIKE || state.inWindup()) {
			DuelManager.face(rival, Decoys.seenAs(player).getEyePosition()); // it falls for doubles too
		}
		if (scripted) {
			int beat = time % 260;
			if (beat == 40) {
				SpellEngine.tryCast(rival, Spell.SOUL_SWARM, Vec3.ZERO);
			} else if (beat == 125) {
				SpellEngine.tryCast(rival, Spell.SKYBREAKER, Vec3.ZERO);
			} else if (beat == 167) {
				SpellEngine.tryCast(rival, Spell.RIFT_STRIKE, Vec3.ZERO);
			}
			return true;
		}
		fight(state);
		return true;
	}

	private void fight(CasterState state) {
		RandomSource random = level.getRandom();
		if (answerIn >= 0 && answerIn-- == 0) {
			if (answer == null) {
				if (rival.onGround()) {
					SpellEngine.impulse(rival, rival.getDeltaMovement().add(0, 0.42, 0));
				}
			} else {
				if (answer == Spell.MIRROR_WARD) {
					DuelManager.face(rival, player.getEyePosition());
				}
				Vec3 sideways = player.position().subtract(rival.position()).cross(new Vec3(0, 1, 0)).normalize().scale(strafe);
				SpellEngine.tryCast(rival, answer, sideways);
			}
		}
		// Circle the player, closing in when far away and backing off when crowded.
		if (state.casting == null && state.stagger == 0 && state.rooted == 0 && rival.onGround()) {
			if (time % 40 == 0 && random.nextBoolean()) {
				strafe = -strafe;
			}
			Vec3 to = player.position().subtract(rival.position()).multiply(1, 0, 1);
			double distance = to.length();
			Vec3 dir = to.normalize();
			double approach = distance > 11 ? 0.11 : distance < 6 ? -0.09 : 0;
			Vec3 step = dir.scale(approach).add(dir.cross(new Vec3(0, 1, 0)).scale(0.08 * strafe));
			rival.setDeltaMovement(step.x, rival.getDeltaMovement().y, step.z);
		}
		CasterState theirs = SpellEngine.state(player);
		if (state.chain != null) {
			// Swing the player up and away, then let go.
			if (time % 22 == 0) {
				Vec3 up = rival.getEyePosition().add(rival.getLookAngle().multiply(1, 0, 1).normalize().scale(4)).add(0, 5, 0);
				DuelManager.face(rival, up);
				state.chain.hurl();
			}
			return;
		}
		if (theirs.comboBy == rival && theirs.comboTimer > 25 && !player.onGround() && state.hitConfirm > 0 && answerIn < 0 && random.nextInt(6) == 0) {
			SpellEngine.tryCast(rival, random.nextBoolean() ? Spell.METEOR_DIVE : Spell.SPECTRAL_BLADES, Vec3.ZERO);
			return;
		}
		if (--nextAttack <= 0 && state.casting == null && answerIn < 0) {
			double distance = player.distanceTo(rival);
			Spell[] pool = distance < 6.5
					? new Spell[] {Spell.EMBER_LASH, Spell.EMBER_LASH, Spell.GALE_BURST, Spell.FROST_FANGS, Spell.TITANS_RISE, Spell.TITANS_RISE, Spell.EMERALD_FIST, Spell.WYRMFIRE}
					: new Spell[] {Spell.SOUL_SWARM, Spell.SKYBREAKER, Spell.RIFT_STRIKE, Spell.SCARLET_CHAINS, Spell.FROST_FANGS, Spell.VOID_STAR,
							Spell.SPECTRAL_BLADES, Spell.EMERALD_FIST, Spell.METEOR_DIVE, Spell.TITANS_RISE, Spell.STASIS};
			SpellEngine.tryCast(rival, pool[random.nextInt(pool.length)], Vec3.ZERO);
			nextAttack = 45 + random.nextInt(40);
		}
	}

	/** The rival reads the player's tells just as the player reads the rival's, and gets it wrong now and then. */
	@Override
	public void onCast(CasterState state) {
		if (scripted || state.caster != player || state.casting.kind != SpellKind.ASSAULT || level.getRandom().nextFloat() < 0.35F) {
			return;
		}
		Spell attack = state.casting;
		int impact = attack.ticksToImpact();
		switch (attack) {
			case SOUL_SWARM -> plan(Spell.OSSUARY_WALL, impact - 8);
			case SKYBREAKER -> plan(Spell.ZENITH_AEGIS, impact - 7);
			case RIFT_STRIKE, EMBER_LASH -> plan(Spell.MIRROR_WARD, impact - 4);
			case SCARLET_CHAINS -> plan(Spell.BLINK, attack.windup + 2);
			case FROST_FANGS -> plan(null, attack.windup + (int) (player.distanceTo(rival) / 1.15) - 4);
			case VOID_STAR -> plan(Spell.GALE_BURST, attack.windup + 8);
			case GALE_BURST -> plan(Spell.OSSUARY_WALL, 1);
			case SPECTRAL_BLADES -> plan(Spell.OSSUARY_WALL, attack.windup - 2);
			case EMERALD_FIST -> plan(Spell.MIRROR_WARD, attack.windup + (int) (player.distanceTo(rival) - 3));
			case TITANS_RISE, STASIS -> plan(Spell.BLINK, attack.windup - 3);
			case METEOR_DIVE -> plan(Spell.ZENITH_AEGIS, 3);
			case WYRMFIRE -> plan(Spell.OSSUARY_WALL, attack.windup - 1);
			default -> {
			}
		}
	}

	private void plan(Spell counter, int delay) {
		answer = counter;
		answerIn = Math.max(1, delay);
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
