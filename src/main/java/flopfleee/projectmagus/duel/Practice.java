package flopfleee.projectmagus.duel;

import flopfleee.projectmagus.magic.CasterState;
import flopfleee.projectmagus.magic.Ringcraft;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.magic.Strikes;
import flopfleee.projectmagus.net.MagusNetworking;
import java.util.Locale;
import net.minecraft.network.protocol.game.ClientboundSetHeldSlotPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;

/**
 * The 2D training room: a dummy that does as it is told, health that comes back after every combo, and a note of what the
 * last combo did. The number keys pick what the dummy does, since there is no hotbar to use them for in a match.
 */
final class Practice {
	enum Drill {
		/** Does nothing at all. */
		STAND,
		/** Blocks standing whenever it can, so only lows and throws get in, and only a real combo keeps going. */
		BLOCK,
		/** The same, crouching: overheads and throws. */
		LOW,
		/** Picks one or the other for each attack. */
		GUESS,
		/** Keeps jumping. */
		JUMP,
		/** Walks up and swings, at every height, for you to block. */
		ATTACK;

		String id() {
			return name().toLowerCase(Locale.ROOT);
		}
	}

	/** The key after the last drill puts everyone back where they started. */
	private static final int RESET = Drill.values().length;
	/** How long after a combo everything fills back up. */
	private static final int REST = 6;

	private final ServerPlayer player;
	private final LivingEntity dummy;
	private final RandomSource random;
	private final int slotBefore;
	private Drill drill;
	private int time;
	private int swing = 40;
	private int quiet;

	private int hits;
	private float damage;
	private int free;
	/** The longest the dummy could have acted for between two hits of the last combo. */
	private int gap;
	private int bestHits;
	private float bestDamage;
	private boolean running;

	Practice(ServerPlayer player, LivingEntity dummy, Drill drill) {
		this.player = player;
		this.dummy = dummy;
		this.drill = drill;
		this.random = dummy.getRandom();
		this.slotBefore = player.getInventory().getSelectedSlot();
		select(drill.ordinal());
	}

	private void select(int slot) {
		player.getInventory().setSelectedSlot(slot);
		player.connection.send(new ClientboundSetHeldSlotPacket(slot));
	}

	Drill drill() {
		return drill;
	}

	int hits() {
		return hits;
	}

	int gap() {
		return gap;
	}

	void set(Drill next) {
		select(next.ordinal());
		change(next);
	}

	private void change(Drill next) {
		drill = next;
		swing = 30;
		CasterState state = SpellEngine.state(dummy);
		state.guardTicks = 0;
		state.guardLow = false;
		tell();
	}

	/** @return whether to put everyone back at the start */
	boolean tick() {
		time++;
		int slot = player.getInventory().getSelectedSlot();
		boolean reset = slot == RESET;
		if (reset) {
			select(drill.ordinal());
		} else if (slot != drill.ordinal() && slot < RESET) {
			change(Drill.values()[slot]);
		}
		CasterState theirs = SpellEngine.state(dummy);
		count(theirs);
		refill(theirs, SpellEngine.state(player));
		if (theirs.fall == Ringcraft.Fall.NONE && !theirs.tumbling) {
			DuelManager.face(dummy, player.getEyePosition());
		}
		act(theirs);
		return reset;
	}

	private void count(CasterState theirs) {
		if (theirs.comboHits > 0 && !running) {
			running = true;
			hits = 0;
			damage = 0;
			gap = 0;
			free = 0;
		}
		if (!running) {
			return;
		}
		if (theirs.comboHits > hits) {
			gap = hits == 0 ? 0 : Math.max(gap, free);
			free = 0;
			hits = theirs.comboHits;
			damage = theirs.comboDamage;
			if (hits > bestHits || hits == bestHits && damage > bestDamage) {
				bestHits = hits;
				bestDamage = damage;
			}
			tell();
		} else if (theirs.comboHits == 0) {
			running = false;
		} else if (theirs.stagger <= 0 && theirs.frozen <= 0 && !theirs.tumbling && theirs.fall == Ringcraft.Fall.NONE) {
			free++;
		}
	}

	/** Once nobody is in a combo, everything comes back: health, mana and cooldowns. */
	private void refill(CasterState theirs, CasterState mine) {
		quiet = theirs.comboHits == 0 && mine.comboHits == 0 && mine.casting == null && mine.strike == null && mine.superTick == 0 && !theirs.tumbling ? quiet + 1 : 0;
		if (quiet != REST) {
			return;
		}
		dummy.setHealth(dummy.getMaxHealth());
		player.setHealth(player.getMaxHealth());
		player.clearFire();
		dummy.clearFire();
		mine.mana = mine.maxMana;
		mine.meter = Ringcraft.METER;
		mine.stamina = Ringcraft.STAMINA;
		mine.clearCooldowns();
	}

	private void act(CasterState state) {
		boolean able = state.stagger <= 0 && state.frozen <= 0 && state.grabbedBy == null && !state.held && state.fall == Ringcraft.Fall.NONE && !state.tumbling && state.blockstun <= 0;
		switch (drill) {
			case BLOCK, LOW, GUESS -> {
				state.guardTicks = 3;
				if (drill != Drill.GUESS) {
					state.guardLow = drill == Drill.LOW;
				}
			}
			case JUMP -> {
				if (able && state.comboHits == 0 && dummy.onGround() && time % 26 == 0) {
					Ringcraft.jump(dummy, 0);
				}
			}
			case ATTACK -> {
				if (!able || state.strike != null || state.comboHits > 0 || !dummy.onGround()) {
					return;
				}
				double way = player.getX() - dummy.getX();
				if (Math.abs(way) > 2) {
					dummy.setDeltaMovement(Math.signum(way) * 0.17, dummy.getDeltaMovement().y, 0);
				} else if (--swing <= 0) {
					swing = 26 + random.nextInt(24);
					Strikes.press(dummy, switch (random.nextInt(6)) {
						case 0 -> new Strikes.Press(false, true, false, false, false);
						case 1 -> new Strikes.Press(true, true, false, false, false);
						case 2, 3 -> new Strikes.Press(true, false, false, false, false);
						case 4 -> new Strikes.Press(false, false, false, false, true);
						default -> new Strikes.Press(false, false, false, false, false);
					});
				}
			}
			default -> {
			}
		}
	}

	/** The player started something, so a guessing dummy guesses again. */
	void provoked() {
		CasterState state = SpellEngine.state(dummy);
		if (drill == Drill.GUESS && state.comboHits == 0) {
			state.guardLow = random.nextBoolean();
		}
	}

	void tell() {
		MagusNetworking.send(player, new MagusNetworking.ArenaPractice(drill.ordinal(), hits, damage, gap, bestHits, bestDamage));
	}

	void finish() {
		if (!player.hasDisconnected()) {
			select(slotBefore);
		} else {
			player.getInventory().setSelectedSlot(slotBefore);
		}
	}
}
