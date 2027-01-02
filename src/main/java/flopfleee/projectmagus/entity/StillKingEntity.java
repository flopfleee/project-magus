package flopfleee.projectmagus.entity;

import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.gear.Suit;
import flopfleee.projectmagus.gear.WearItem;
import flopfleee.projectmagus.hour.Hour;
import flopfleee.projectmagus.hour.Palace;
import flopfleee.projectmagus.item.Arm;
import flopfleee.projectmagus.item.MagusItems;
import flopfleee.projectmagus.lore.Pages;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.net.FxKind;
import flopfleee.projectmagus.realm.Realms;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.ArrayDeque;
import java.util.Deque;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Ansur. He has been holding a door shut since the end of the world, and he has one hand free. He doesn't want to fight anybody,
 * and nobody who knows what he's doing would want to fight him. But he can't go on doing it, and he can't stop, and somebody has to
 * tell him that it's all right.
 *
 * <p>Twice he tries to go back to before any of it started. Don't let him.
 */
public class StillKingEntity extends RealmBoss<StillKingEntity.Act> {
	public enum Act {
		NONE(0),
		ARRIVE(130),
		/** The hands off a dozen clocks, all pointing at you. There's always a gap. */
		HANDS(84),
		/** The floor is a clock. Jump over it. */
		SWEEP(176),
		/** One o'clock, two o'clock, and so on. Follow it round. */
		TWELVE(130),
		/** With the big one. */
		CUT(102),
		/** You were over there a moment ago, so that's where you are. */
		RECALL(84),
		/** Everything stops but him. */
		STOP(96),
		/** He winds it back. It doesn't work, if somebody won't let it. */
		WIND_BACK(210),
		/** It hasn't gone back. */
		UNDONE(90),
		GONE(430);

		final int ticks;

		Act(int ticks) {
			this.ticks = ticks;
		}
	}

	private static final List<Act> FIRST = List.of(Act.HANDS, Act.SWEEP, Act.TWELVE, Act.CUT);
	private static final List<Act> SECOND = List.of(Act.HANDS, Act.SWEEP, Act.TWELVE, Act.CUT, Act.RECALL, Act.STOP);

	/** What HOUR is showing. */
	public static final int FX_ARRIVE = 30, FX_SWEEP = 31, FX_SLICE = 32, FX_STRUCK = 33, FX_LINE = 34, FX_CUT = 35, FX_GHOST = 36, FX_RECALLED = 37, FX_BLAST = 38, FX_STOPPED = 39, FX_WIND = 40, FX_UNDONE = 41, FX_OPEN = 42, FX_GONE = 43;
	public static final double SWEEP_SPEED = Math.PI * 2 / 92, BLAST = 4, LUNGE = 2.1, TALL = 0.95;
	public static final int SWEEP_FROM = 26, SLICE_EVERY = 8, SLICE_WARNS = 22, TURNS = 145;
	/** How much it takes to make him stop winding it back. */
	public static final float ENOUGH = 55;
	private static final float SECOND_AT = 0.7F, THIRD_AT = 0.36F;

	private record Slice(int which, int when) {
	}

	private final List<Slice> slices = new ArrayList<>();
	private final Map<UUID, Deque<Vec3>> been = new HashMap<>();
	private final Map<UUID, Vec3> back = new HashMap<>();
	private final Map<UUID, Integer> swept = new HashMap<>();
	private double sweepFrom;
	private int first;
	private float told;
	private int tries;

	public StillKingEntity(EntityType<? extends StillKingEntity> type, Level level) {
		super(type, level, "still_king", BossEvent.BossBarColor.YELLOW, 0xF0E0A8);
	}

	public static AttributeSupplier.Builder attributes() {
		return RealmBoss.attributes(780, 5);
	}

	/** Where the door is that he's got hold of. */
	public static Vec3 gate(Vec3 middle) {
		return middle.add(0, 0, -Palace.RING + 1);
	}

	@Override
	protected Act[] acts() {
		return Act.values();
	}

	@Override
	protected int length(Act act) {
		return act.ticks;
	}

	@Override
	protected Vec3 home() {
		return Palace.throne();
	}

	@Override
	protected double ring() {
		return elsewhere != null ? room : Palace.RING;
	}

	@Override
	protected FxKind kind() {
		return FxKind.HOUR;
	}

	public void settle() {
		Vec3 at = middle().add(0, 0, -ring() + 7);
		snapTo(at.x, at.y, at.z, 0, 0);
		setYHeadRot(0);
		setYBodyRot(0);
		entityReady = true;
	}

	private boolean entityReady;

	@Override
	protected boolean untouchable() {
		return act() == Act.ARRIVE || act() == Act.GONE;
	}

	@Override
	protected float hurts(LivingEntity by) {
		return act() == Act.UNDONE ? 1.6F : 1;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		float before = getHealth();
		boolean hurt = super.hurtServer(level, source, amount);
		if (act() == Act.WIND_BACK) {
			told += Math.max(0, before - getHealth());
			if (told >= ENOUGH) {
				begin(Act.UNDONE);
			}
		}
		return hurt;
	}

	@Override
	protected List<Act> choices() {
		return phase() == 1 ? FIRST : SECOND;
	}

	@Override
	protected double stand() {
		return 6;
	}

	@Override
	protected float pace() {
		// He can only go as far as his arm will reach, to begin with.
		return phase() == 1 ? 0.1F : phase() == 2 ? 0.16F : 0.22F;
	}

	@Override
	protected int pause() {
		return phase() == 1 ? 28 : phase() == 2 ? 20 : 12;
	}

	@Override
	protected boolean turn() {
		if (entityReady) {
			entityReady = false;
			begin(Act.ARRIVE);
			return true;
		}
		float left = getHealth() / getMaxHealth();
		if (phase() == 1 && left <= SECOND_AT || phase() == 2 && left <= THIRD_AT) {
			phase(phase() + 1);
			begin(Act.WIND_BACK);
			return true;
		}
		return false;
	}

	@Override
	protected void started(ServerLevel level, Act act) {
		switch (act) {
			case ARRIVE -> {
				show(FX_ARRIVE, position(), Vec3.ZERO);
				MagusSounds.play(level, position(), MagusSounds.KING_SIGH, 3, 1);
			}
			case WIND_BACK -> {
				told = 0;
				clear(level);
				say(tries++ == 0 ? "back" : "back.again");
				show(FX_WIND, position(), new Vec3(Act.WIND_BACK.ticks, 0, 0));
				MagusSounds.play(level, position(), MagusSounds.KING_WIND, 4, 1);
				for (ServerPlayer player : company()) {
					player.sendOverlayMessage(Component.translatable("hint.projectmagus.still_king.back").withColor(0xFFE8B0));
				}
			}
			case UNDONE -> {
				show(FX_UNDONE, chest(), Vec3.ZERO);
				MagusSounds.play(level, position(), MagusSounds.KING_HURT, 3, 1);
				say(tries == 1 ? "undone" : "undone.again");
			}
			case GONE -> {
				clear(level);
				MagusSounds.play(level, position(), MagusSounds.KING_SIGH, 4, 0.8F);
			}
			default -> {
			}
		}
	}

	@Override
	protected void clear(ServerLevel level) {
		slices.clear();
		back.clear();
		AABB all = new AABB(middle(), middle()).inflate(ring() + 12, 20, ring() + 12);
		level.getEntitiesOfClass(DartEntity.class, all).forEach(net.minecraft.world.entity.Entity::discard);
	}

	@Override
	protected void given(ServerLevel level) {
		Hour.gone(this);
		discard();
	}

	private void hands(ServerLevel level, int many, double turn, int hang) {
		if (prey == null) {
			return;
		}
		Vec3 at = prey.position().add(0, 1, 0);
		for (int i = 0; i < 12; i++) {
			if (i >= many) {
				continue; // which is where you go
			}
			double a = turn + Math.PI / 6 * i;
			Vec3 from = at.add(Math.cos(a) * 7, 0.15, Math.sin(a) * 7);
			level.addFreshEntity(new DartEntity(level, this, DartEntity.Look.HAND, from, at.subtract(from), 1.25, 5, 2.6F).after(hang));
		}
		MagusSounds.play(level, at, MagusSounds.CLOCK_TICK, 2, 0.8F);
	}

	private void slice(int which, int later) {
		slices.add(new Slice(Math.floorMod(which, 12), tickCount + later));
		show(FX_SLICE, middle(), new Vec3(Math.floorMod(which, 12), later, ring()));
	}

	/** Which of the twelve that is. */
	public static int slice(Vec3 off) {
		return Math.floorMod((int) Math.floor((Math.atan2(off.z, off.x) + Math.PI) / (Math.PI / 6)), 12);
	}

	/** Where the hand has got to. */
	public static double hand(double from, float since, boolean other) {
		float t = Math.max(0, since - SWEEP_FROM);
		return other ? from + Math.PI - t * SWEEP_SPEED * 0.55 : from + t * SWEEP_SPEED;
	}

	@Override
	protected void always(ServerLevel level) {
		for (ServerPlayer player : company()) {
			Deque<Vec3> steps = been.computeIfAbsent(player.getUUID(), id -> new ArrayDeque<>());
			steps.addLast(player.position());
			if (steps.size() > 50) {
				steps.removeFirst();
			}
		}
		for (Slice slice : List.copyOf(slices)) {
			if (tickCount < slice.when) {
				continue;
			}
			slices.remove(slice);
			show(FX_STRUCK, middle(), new Vec3(slice.which, 0, ring()));
			MagusSounds.play(level, middle(), MagusSounds.NUMERAL, 2, 0.75F + 0.05F * ((slice.which - first + 24) % 12));
			for (LivingEntity near : foes(middle(), ring() + 1)) {
				Vec3 off = near.position().subtract(middle());
				if (off.horizontalDistance() > 2.5 && slice(off) == slice.which && near.getY() < middle().y + 2.4) {
					hit(near, "kings_hour", 11, new Vec3(0, 0.5, 0));
				}
			}
		}
	}

	private void lunge(ServerLevel level, int in) {
		if (in == 0) {
			face(aimed(), 360);
			way = ahead();
			struck.clear();
			show(FX_LINE, position(), way.scale(16));
		} else if (in == 16) {
			show(FX_CUT, position(), way.scale(16));
			MagusSounds.play(level, position(), MagusSounds.MAUL_SWING, 2.2F, 1.4F);
		}
		if (in >= 16 && in < 27) {
			glide(way.scale(1.45));
			for (LivingEntity near : foes(position(), LUNGE)) {
				if (struck.add(near.getUUID())) {
					if (parried(near)) {
						return;
					}
					hit(near, "kings_hand", 11, way.scale(0.4).add(0, 0.3, 0));
				}
			}
		}
	}

	@Override
	protected void run(ServerLevel level, Act act, int t) {
		switch (act) {
			case ARRIVE -> {
				if (t == 20) {
					say("arrive");
				}
				if (t == 84) {
					say("arrive.sorry");
				}
			}
			case HANDS -> {
				face(aimed(), 8);
				if (t == 8) {
					hands(level, 9, random.nextDouble() * 6.28, 26);
				}
				if (t == 44 && phase() > 1) {
					hands(level, 9, random.nextDouble() * 6.28, 24);
				}
			}
			case SWEEP -> {
				Vec3 to = middle().subtract(position()).multiply(1, 0, 1);
				if (to.length() > 0.3) {
					glide(to.normalize().scale(Math.min(0.9, to.length())));
				}
				if (t == 4) {
					// It always starts behind you.
					Vec3 off = aimed().subtract(middle());
					sweepFrom = Math.atan2(off.z, off.x) + 0.9;
					swept.clear();
					show(FX_SWEEP, middle(), new Vec3(sweepFrom, phase() > 2 ? 1 : 0, ring()));
					MagusSounds.play(level, middle(), MagusSounds.KING_WIND, 2, 1.5F);
				}
				if (t - 4 > SWEEP_FROM && t - 4 < TURNS) {
					for (int which = 0; which < (phase() > 2 ? 2 : 1); which++) {
						double at = hand(sweepFrom, t - 4, which == 1);
						Vec3 along = new Vec3(Math.cos(at), 0, Math.sin(at));
						for (LivingEntity near : foes(middle(), ring() * (which == 1 ? 0.62 : 1) + 1)) {
							Vec3 off = near.position().subtract(middle()).multiply(1, 0, 1);
							if (off.dot(along) > 1 && Math.abs(off.x * along.z - off.z * along.x) < 0.75 && near.getY() < middle().y + TALL && tickCount - swept.getOrDefault(near.getUUID(), -99) > 20) {
								swept.put(near.getUUID(), tickCount);
								hit(near, "kings_sweep", 9, new Vec3(0, 0.45, 0));
							}
						}
					}
				}
			}
			case TWELVE -> {
				if (t == 6) {
					first = slice(aimed().subtract(middle())) + 1;
					say("twelve." + Math.min(2, phase() - 1));
				}
				if (t >= 8 && (t - 8) % SLICE_EVERY == 0 && (t - 8) / SLICE_EVERY < 12) {
					int n = (t - 8) / SLICE_EVERY;
					slice(first + n, SLICE_WARNS);
					if (phase() > 1) {
						slice(first + n + 6, SLICE_WARNS);
					}
				}
			}
			case CUT -> {
				if (t >= 4 && t < 100) {
					lunge(level, (t - 4) % 32);
				}
			}
			case RECALL -> {
				face(aimed(), 8);
				if (t == 6) {
					say("recall");
					back.clear();
					for (ServerPlayer player : company()) {
						Deque<Vec3> steps = been.get(player.getUUID());
						Vec3 was = steps == null || steps.isEmpty() ? player.position() : steps.getFirst();
						Vec3 on = inside(was);
						back.put(player.getUUID(), on);
						show(FX_GHOST, on, new Vec3(player.getId(), 28, 0));
					}
				}
				if (t == 34) {
					for (ServerPlayer player : company()) {
						Vec3 to = back.get(player.getUUID());
						if (to != null) {
							show(FX_RECALLED, player.position(), to.subtract(player.position()));
							player.teleportTo(level, to.x, to.y, to.z, Set.of(), player.getYRot(), player.getXRot(), true);
							SpellEngine.stagger(player, 6);
							MagusSounds.play(level, to, MagusSounds.HOUR_STOP, 1.5F, 1.3F);
						}
					}
					for (Vec3 at : new HashSet<>(back.values())) {
						show(12, at, new Vec3(BLAST, 26, 0));
					}
				}
				if (t == 60) {
					for (Vec3 at : new HashSet<>(back.values())) {
						show(FX_BLAST, at, new Vec3(BLAST, 0, 0));
						MagusSounds.play(level, at, MagusSounds.NUMERAL, 2.5F, 0.6F);
						for (LivingEntity near : foes(at, BLAST)) {
							if (near.getY() < at.y + 3) {
								hit(near, "kings_recall", 13, near.position().subtract(at).multiply(1, 0, 1).normalize().scale(0.5).add(0, 0.45, 0));
							}
						}
					}
					back.clear();
				}
			}
			case STOP -> {
				if (t == 6) {
					say("stop");
				}
				if (t == 22 && prey != null) {
					// You can see all of it. You just can't do anything about it yet.
					for (ServerPlayer player : company()) {
						player.setDeltaMovement(Vec3.ZERO);
						player.needsSync = true;
						SpellEngine.stagger(player, 24);
						SpellEngine.setRooted(player, 24);
						player.sendOverlayMessage(Component.translatable("hint.projectmagus.still_king.stopped").withColor(0xF0E0A8));
					}
					show(FX_STOPPED, middle(), new Vec3(24, 0, ring()));
					MagusSounds.play(level, middle(), MagusSounds.HOUR_STOP, 3, 0.7F);
				}
				if (t >= 24 && t < 44 && prey != null) {
					int i = t - 24;
					if (i < 14) {
						// A wall of them on one side, one at a time, and then him behind it.
						double turn = Math.atan2(getZ() - prey.getZ(), getX() - prey.getX());
						double a = turn + (i - 6.5) * 0.2;
						Vec3 at = prey.position().add(0, 1, 0), from = at.add(Math.cos(a) * 8, 0.3 + 1.2 * (i % 2), Math.sin(a) * 8);
						Vec3 to = at.subtract(from).add(new Vec3(-Math.sin(turn), 0, Math.cos(turn)).scale((i - 6.5) * 0.34));
						level.addFreshEntity(new DartEntity(level, this, DartEntity.Look.HAND, from, to, 1.35, 7, 2.6F).after(36));
						if (i % 2 == 0) {
							MagusSounds.play(level, from, MagusSounds.CLOCK_TICK, 1.5F, 0.9F + 0.03F * i);
						}
					}
				}
				if (t == 46) {
					MagusSounds.play(level, middle(), MagusSounds.HOUR_START, 2.5F, 1);
				}
			}
			case WIND_BACK -> {
				face(aimed(), 4);
				if (t > 24) {
					heal(getMaxHealth() * 0.0014F);
				}
				if (t > 30 && t % 54 == 0) {
					hands(level, 8, random.nextDouble() * 6.28, 28);
				}
				if (t == Act.WIND_BACK.ticks - 1) {
					say("minute");
				}
			}
			case GONE -> finish(level, t);
			default -> {
			}
		}
	}

	private void finish(ServerLevel level, int t) {
		switch (t) {
			case 30 -> say("end1");
			case 100 -> say("end2");
			case 180 -> say("end3");
			case 236 -> say("end4");
			case 310 -> say("end5");
			case 340 -> {
				show(FX_OPEN, gate(middle()), Vec3.ZERO);
				MagusSounds.play(level, gate(middle()), MagusSounds.GATE_OPENS, 5, 1);
				for (ServerPlayer player : rewarded()) {
					reward(player);
				}
			}
			case 390 -> {
				show(FX_GONE, chest(), Vec3.ZERO);
				MagusSounds.play(level, position(), MagusSounds.HOUR_START, 3, 0.7F);
			}
			default -> {
			}
		}
		if (t >= Act.GONE.ticks) {
			Hour.beaten(this);
			discard();
		}
	}

	private void reward(ServerPlayer player) {
		Realms.give(player, new ItemStack(MagusItems.SPARE_SECOND, 12 + random.nextInt(9)));
		boolean first = Hour.seal(player);
		if (first) {
			Realms.give(player, new ItemStack(MagusItems.HOUR_SEAL));
			player.sendSystemMessage(Component.translatable("message.projectmagus.still_king.trusted").withColor(0xF0E0A8));
		}
		if (first || random.nextFloat() < 0.2F) {
			Realms.give(player, new ItemStack(MagusItems.STILL_HOURGLASS));
		}
		if (first || random.nextFloat() < 0.5F) {
			Realms.give(player, new ItemStack(MagusItems.ARMS.get(Arm.HOUR_HAND)));
		}
		Realms.give(player, WearItem.of(Suit.HOURGUARD, random));
		Pages.award(player, Pages.From.KING);
		flopfleee.projectmagus.magic.Mastery.earn(player, 210);
		player.sendSystemMessage(Component.translatable("message.projectmagus.still_king.reward").withColor(0xC0C8FF));
	}

	@Override
	protected boolean holdsAnyone() {
		return act() != Act.GONE;
	}

	@Override
	protected Act ending() {
		return Act.GONE;
	}
}
