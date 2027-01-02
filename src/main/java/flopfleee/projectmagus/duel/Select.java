package flopfleee.projectmagus.duel;

import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.magic.Variations;
import flopfleee.projectmagus.magic.Variations.Variation;
import flopfleee.projectmagus.net.MagusNetworking;
import java.util.Collection;
import java.util.List;
import java.util.Random;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

/**
 * Picking a variation before a duel. Both of them do it at the same time and on the same screen, so each can see what the
 * other one is looking at, and change their mind because of it, until they have both locked something in.
 */
public final class Select {
	/** How long two people get. Nobody is hurried along by a computer. */
	public static final int TIME = 45 * 20;
	/** Long enough to see what the other one went for. */
	public static final int LOCKED = 30;

	static final class Side {
		final ServerPlayer player;
		List<Variation> choices;
		int at;
		boolean ready;
		/** Whether they have gone off to change one. */
		boolean editing;

		Side(ServerPlayer player) {
			this.player = player;
			this.choices = Variations.choices(player);
			this.at = Math.clamp(Variations.of(player).last(), 0, choices.size() - 1);
		}

		/** A computer, which made its mind up long ago. */
		Side(String name, Collection<Spell> book) {
			this.player = null;
			this.choices = List.of(new Variation(name, book.stream().map(Spell::id).limit(8).toList()));
			this.ready = true;
		}
	}

	final Side[] sides;
	private int clock;
	private int locked = -1;
	private int time;
	private boolean changed = true;

	Select(Side one, Side two) {
		this.sides = new Side[] {one, two};
		this.clock = one.player != null && two.player != null ? TIME : -1;
	}

	private Side of(ServerPlayer player) {
		return sides[0].player == player ? sides[0] : sides[1].player == player ? sides[1] : null;
	}

	/** The last that the two of them were told, for tests. */
	private MagusNetworking.SelectState told;
	private final List<List<Variation>> shown = new java.util.ArrayList<>(List.of(List.of(), List.of()));

	public MagusNetworking.SelectState told() {
		return told;
	}

	public List<Variation> shown(int side) {
		return shown.get(side);
	}

	private void send(CustomPacketPayload payload) {
		if (payload instanceof MagusNetworking.SelectState state) {
			told = state;
		} else if (payload instanceof MagusNetworking.SelectList list) {
			shown.set(list.side(), list.choices());
		}
		for (Side side : sides) {
			if (side.player != null) {
				MagusNetworking.send(side.player, payload);
			}
		}
	}

	/** Which one they are on, for tests. */
	public int at(ServerPlayer player) {
		return of(player).at;
	}

	public boolean ready(ServerPlayer player) {
		return of(player).ready;
	}

	/** For tests: skips to the last second. */
	public void hurry() {
		clock = 20;
	}

	/** Something that one of them did on the screen. */
	void handle(ServerPlayer player, MagusNetworking.SelectDo payload) {
		Side side = of(player);
		if (side == null || locked >= 0) {
			return;
		}
		int at = Math.clamp(payload.at(), 0, side.choices.size() - 1);
		switch (payload.what()) {
			case MagusNetworking.SelectDo.LOOK -> {
				if (!side.ready && side.at != at) {
					side.at = at;
					changed = true;
				}
			}
			case MagusNetworking.SelectDo.LOCK -> {
				if (!side.ready) {
					side.at = at;
					side.ready = true;
					side.editing = false;
					changed = true;
					for (Side each : sides) {
						if (each.player != null) {
							MagusSounds.play(each.player.level(), each.player.position(), MagusSounds.LEARN, 0.7F, side == sides[0] ? 1.5F : 1.25F);
						}
					}
				}
			}
			case MagusNetworking.SelectDo.UNLOCK -> {
				if (side.ready) {
					side.ready = false;
					changed = true;
				}
			}
			case MagusNetworking.SelectDo.EDIT, MagusNetworking.SelectDo.BACK -> {
				boolean editing = payload.what() == MagusNetworking.SelectDo.EDIT && !side.ready;
				if (side.editing != editing) {
					side.editing = editing;
					changed = true;
				}
			}
			default -> {
			}
		}
	}

	/** @return whether they have both picked */
	boolean tick() {
		time++;
		for (int i = 0; i < 2; i++) {
			Side side = sides[i];
			if (side.player != null && !side.ready) {
				List<Variation> now = Variations.choices(side.player);
				if (!now.equals(side.choices)) {
					side.choices = now;
					side.at = Math.min(side.at, now.size() - 1);
					send(new MagusNetworking.SelectList(i, now));
					changed = true;
				}
			}
			if (time == 1) {
				send(new MagusNetworking.SelectList(i, side.choices));
			}
		}
		if (locked < 0 && clock > 0 && --clock == 0) {
			sides[0].ready = sides[1].ready = true; // whatever they were looking at
			changed = true;
		}
		if (locked < 0 && sides[0].ready && sides[1].ready && time > 20) {
			locked = LOCKED;
			changed = true;
		}
		if (changed || time % 20 == 0) {
			changed = false;
			send(new MagusNetworking.SelectState(clock, locked >= 0, sides[0].at, sides[0].ready, sides[0].editing, sides[1].at, sides[1].ready, sides[1].editing));
		}
		return locked >= 0 && --locked < 0;
	}

	void apply() {
		for (Side side : sides) {
			if (side.player != null) {
				boolean random = side.at == side.choices.size() - 1;
				Variations.lend(side.player, random ? Variations.random(side.player, new Random()) : side.choices.get(side.at).slots(), random ? -1 : side.at);
			}
		}
	}
}
