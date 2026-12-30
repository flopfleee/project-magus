package flopfleee.projectmagus.duel;

import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.ProjectMagus;
import flopfleee.projectmagus.magic.CasterState;
import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.magic.Spellbook;
import flopfleee.projectmagus.magic.Strikes;
import flopfleee.projectmagus.net.FxKind;
import flopfleee.projectmagus.net.MagusNetworking;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * A side-on fight: two mages on one line, rounds against the clock, best of three. Everything they do is the ordinary
 * combat system. This only keeps them on the line, keeps score, and sends everyone home afterwards.
 */
public final class Match2D implements DuelManager.Bout {
	public enum Phase {
		/** Waiting for the players' games to finish loading the stage. */
		LOADING,
		INTRO, FIGHT, KNOCKOUT,
		/** The match is won, and the loser is still just about standing. One more hit ends it in style. */
		FINISH,
		FINISHER, OVER
	}

	/** How a match can be ended, depending on what lands last. */
	private enum Finisher {
		/** A strike: turned to ice, and broken. */
		SHATTER,
		/** A sweep: the ground opens. */
		BURY,
		/** A spell: lifted into the sky and struck down by all of it. */
		JUDGEMENT
	}

	private static final Identifier RULES = ProjectMagus.id("arena");
	private static final float HEALTH = 40;
	private static final int WINS = 2;
	private static final int MOST_ROUNDS = 5;
	public static final int ROUND_TICKS = 90 * 20;
	private static final int INTRO_TICKS = 66;
	private static final int KNOCKOUT_TICKS = 70;
	private static final int FINISH_TICKS = 160;
	private static final int FINISHER_TICKS = 84;
	private static final int OVER_TICKS = 110;
	private static final double START = 4.5;

	private static final class Fighter {
		final LivingEntity body;
		/** Null for the computer. */
		final ServerPlayer player;
		final Component name;
		final Difficulty difficulty;
		final Set<Spell> book;
		MageMind mind;
		int wins;
		/** Whether anything has got through to them this round, even if they have healed since. */
		boolean touched;

		Fighter(LivingEntity body, Component name, Difficulty difficulty, Set<Spell> book) {
			this.body = body;
			this.player = body instanceof ServerPlayer player ? player : null;
			this.name = name;
			this.difficulty = difficulty;
			this.book = book;
		}
	}

	private final Stage stage;
	private final Fighter first;
	private final Fighter second;
	/** Someone watching two computers fight, or null. */
	private final ServerPlayer viewer;
	/** What to type for another go. */
	private final String again;
	private Phase phase = Phase.LOADING;
	private int time;
	private int clock = ROUND_TICKS;
	private int round;
	private Fighter winner;
	private Finisher finisher;
	private Vec3 finishedAt = Vec3.ZERO;
	private boolean done;
	/** Set when this is a practice session, with no clock and no winner. */
	private Practice practice;

	private Match2D(Stage stage, Fighter first, Fighter second, ServerPlayer viewer, String again) {
		this.stage = stage;
		this.first = first;
		this.second = second;
		this.viewer = viewer;
		this.again = again;
	}

	// ------------------------------------------------------------------ starting one

	private static Stage.Theme pick(Stage.Theme theme) {
		return theme != null ? theme : Stage.Theme.values()[new Random().nextInt(Stage.Theme.values().length)];
	}

	/** One player against the computer. @param theme where, or null for anywhere */
	public static Match2D versus(ServerPlayer player, Difficulty difficulty, Stage.Theme theme) {
		DuelManager.stopInvolving(player);
		DuelManager.stopWatchedBy(player);
		Stage stage = Stage.open(player.level().getServer(), pick(theme));
		if (stage == null) {
			return null;
		}
		Random random = new Random();
		Fighter rival = computer(stage, 1, random.nextInt(ExhibitionBout.NAMES.size()), random.nextInt(ExhibitionBout.SKINS.size()), difficulty, random);
		return start(new Match2D(stage, human(player), rival, null, "/magus 2d " + difficulty.id()));
	}

	public static Match2D versus(ServerPlayer one, ServerPlayer two, Stage.Theme theme) {
		for (ServerPlayer player : List.of(one, two)) {
			DuelManager.stopInvolving(player);
			DuelManager.stopWatchedBy(player);
		}
		Stage stage = Stage.open(one.level().getServer(), pick(theme));
		return stage == null ? null : start(new Match2D(stage, human(one), human(two), null, null));
	}

	/** One player and a dummy. If they are already practising, it only changes what the dummy does. @param drill null to leave it be */
	public static Match2D practice(ServerPlayer player, Practice.Drill drill, Stage.Theme theme) {
		Match2D now = DuelManager.match(player);
		if (now != null && now.practice != null && theme == null) {
			if (drill != null) {
				now.practice.set(drill);
			}
			return now;
		}
		DuelManager.stopInvolving(player);
		DuelManager.stopWatchedBy(player);
		Stage stage = Stage.open(player.level().getServer(), pick(theme));
		if (stage == null) {
			return null;
		}
		Component name = Component.translatable("entity.projectmagus.training_dummy");
		Mannequin dummy = DuelManager.spawnMage(stage.level(), stage.centre().add(START, 0, 0), 90, "straw_dummy", name);
		dummy.addTag("projectmagus.fighter");
		Match2D match = start(new Match2D(stage, human(player), new Fighter(dummy, name, null, Set.of()), null, null));
		match.practice = new Practice(player, dummy, drill == null ? Practice.Drill.STAND : drill);
		return match;
	}

	/** Two computers, for someone to watch. */
	public static Match2D watch(ServerPlayer viewer, Stage.Theme theme) {
		DuelManager.stopInvolving(viewer);
		DuelManager.stopWatchedBy(viewer);
		Stage stage = Stage.open(viewer.level().getServer(), pick(theme));
		if (stage == null) {
			return null;
		}
		Random random = new Random();
		int name = random.nextInt(ExhibitionBout.NAMES.size());
		int skin = random.nextInt(ExhibitionBout.SKINS.size());
		Match2D match = new Match2D(stage, computer(stage, -1, name, skin, Difficulty.HARD, random),
				computer(stage, 1, (name + 5) % ExhibitionBout.NAMES.size(), (skin + 1) % ExhibitionBout.SKINS.size(), Difficulty.HARD, random), viewer, "/magus 2d watch");
		return start(match);
	}

	private static Fighter human(ServerPlayer player) {
		return new Fighter(player, player.getName(), null, Set.of());
	}

	private static Fighter computer(Stage stage, int side, int name, int skin, Difficulty difficulty, Random random) {
		Component title = Component.literal(ExhibitionBout.NAMES.get(name));
		Mannequin mage = DuelManager.spawnMage(stage.level(), stage.centre().add(side * START, 0, 0), side * 90, ExhibitionBout.SKINS.get(skin), title);
		mage.addTag("projectmagus.fighter");
		return new Fighter(mage, title, difficulty, difficulty.book(random));
	}

	private static Match2D start(Match2D match) {
		for (ServerPlayer player : match.audience()) {
			ReturnTicket.issue(player);
			player.stopRiding();
			player.closeContainer();
			if (player.isSleeping()) {
				player.stopSleeping();
			}
			Vec3 at = player == match.first.body ? match.spot(-1) : player == match.second.body ? match.spot(1) : match.stage.centre().add(0, 6, 16);
			boolean fights = match.fighter(player) != null;
			player.setGameMode(fights ? GameType.ADVENTURE : GameType.SPECTATOR);
			player.teleportTo(match.stage.level(), at.x, at.y, at.z, Set.of(), player == match.first.body ? -90 : player == match.second.body ? 90 : 180, 0, true);
			player.setDeltaMovement(Vec3.ZERO);
			if (fights && !Spellbook.of(player).awakened()) {
				// Never opened a grimoire: their fists still work in here.
				player.sendSystemMessage(Component.translatable("arena.projectmagus.no_spells").withStyle(ChatFormatting.GRAY));
			}
		}
		for (Fighter fighter : List.of(match.first, match.second)) {
			// The same for everyone: forty health, and nothing that armour would soak up.
			rule(fighter.body, Attributes.MAX_HEALTH, HEALTH - (float) fighter.body.getAttributeValue(Attributes.MAX_HEALTH), AttributeModifier.Operation.ADD_VALUE);
			for (Holder<Attribute> bonus : List.of(Attributes.ARMOR, Attributes.ARMOR_TOUGHNESS, Attributes.KNOCKBACK_RESISTANCE)) {
				rule(fighter.body, bonus, -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
			}
		}
		DuelManager.add(match);
		for (ServerPlayer player : match.audience()) {
			MagusNetworking.send(player, new MagusNetworking.Arena(true, match.first.body.getId(), match.second.body.getId(), match.first.name, match.second.name, match.stage.centre(), Stage.HALF_WIDTH));
		}
		match.first.body.setHealth(HEALTH);
		match.second.body.setHealth(HEALTH);
		match.hold(true);
		match.tell();
		return match;
	}

	private static void rule(LivingEntity entity, Holder<Attribute> attribute, float amount, AttributeModifier.Operation operation) {
		AttributeInstance instance = entity.getAttribute(attribute);
		if (instance != null) {
			instance.addOrUpdateTransientModifier(new AttributeModifier(RULES, amount, operation));
		}
	}

	// ------------------------------------------------------------------ who's who

	private List<ServerPlayer> audience() {
		List<ServerPlayer> all = new ArrayList<>();
		for (ServerPlayer player : new ServerPlayer[] {first.player, second.player, viewer}) {
			if (player != null) {
				all.add(player);
			}
		}
		return all;
	}

	private Fighter fighter(LivingEntity body) {
		return body == first.body ? first : body == second.body ? second : null;
	}

	private Fighter other(Fighter fighter) {
		return fighter == first ? second : first;
	}

	private Vec3 spot(int side) {
		return stage.centre().add(side * START, 0, 0);
	}

	public Phase phase() {
		return phase;
	}

	public int round() {
		return round;
	}

	public int wins(LivingEntity body) {
		return fighter(body).wins;
	}

	public LivingEntity foe(LivingEntity body) {
		return other(fighter(body)).body;
	}

	public LivingEntity left() {
		return first.body;
	}

	public LivingEntity right() {
		return second.body;
	}

	public Stage stage() {
		return stage;
	}

	/** Null unless this is a practice session. */
	Practice practice() {
		return practice;
	}

	/** For tests: what the last practice combo came to, as hits and the longest gap in it. */
	public int[] practiceCombo() {
		return new int[] {practice.hits(), practice.gap()};
	}

	/** For tests: the computers stop thinking for the rest of the round. */
	public void muzzle() {
		first.mind = null;
		second.mind = null;
	}

	/** For tests: skips to the last second of the round. */
	public void runDownTheClock() {
		clock = 20;
	}

	// ------------------------------------------------------------------ the fight

	@Override
	public boolean tick() {
		for (ServerPlayer player : audience()) {
			if (player.hasDisconnected() || player.isRemoved() || player.level() != stage.level()) {
				Fighter left = fighter(player);
				if (left != null && other(left).player != null) {
					other(left).player.sendSystemMessage(Component.translatable("arena.projectmagus.left", left.name));
				}
				return false;
			}
		}
		if (first.body.isRemoved() || second.body.isRemoved()) {
			return false;
		}
		time++;
		switch (phase) {
			case LOADING -> {
				if (time > 100 || time > 10 && audience().stream().allMatch(player -> player.connection.hasClientLoaded())) {
					startRound();
					if (practice != null) {
						banner(Component.translatable("arena.projectmagus.practice"), 0x8CF08A, 34);
						practice.tell();
					}
				}
			}
			case INTRO -> {
				if (time == 12) {
					boolean last = first.wins == WINS - 1 && second.wins == WINS - 1;
					banner(last ? Component.translatable("arena.projectmagus.final_round") : Component.translatable("arena.projectmagus.round", round), 0xE9DDFF, 34);
					sound(MagusSounds.RITUAL_WARNING, 0.9F, 1.25F);
				}
				if (time >= INTRO_TICKS) {
					banner(Component.translatable("arena.projectmagus.fight"), 0xFFB545, 22);
					sound(MagusSounds.DIVE_IMPACT, 0.9F, 1.3F);
					hold(false);
					enter(Phase.FIGHT);
				}
			}
			case FIGHT -> {
				if (practice != null) {
					if (practice.tick()) {
						startRound();
					}
					break;
				}
				for (Fighter fighter : List.of(first, second)) {
					fighter.touched |= fighter.body.getHealth() < HEALTH - 0.01F;
				}
				think(first);
				think(second);
				if (--clock <= 0) {
					timeUp();
				} else if (clock <= 200 && clock % 20 == 0) {
					sound(net.minecraft.sounds.SoundEvents.NOTE_BLOCK_HAT.value(), 0.7F, clock <= 60 ? 1.6F : 1.1F);
				}
			}
			case KNOCKOUT -> {
				if (time >= KNOCKOUT_TICKS) {
					if (first.wins >= WINS || second.wins >= WINS || round >= MOST_ROUNDS) {
						finale();
					} else {
						startRound();
					}
				}
			}
			case FINISH -> {
				think(winner);
				LivingEntity loser = other(winner).body;
				if (time % 40 == 1) {
					MagusNetworking.animate(loser, "dazed");
				}
				if (time >= FINISH_TICKS) {
					MagusNetworking.animate(loser, "knockout");
					finale();
				}
			}
			case FINISHER -> perform();
			case OVER -> {
				if (time >= OVER_TICKS) {
					return false;
				}
			}
		}
		keepToTheLine();
		if (time % 10 == 0) {
			tell();
		}
		return true;
	}

	private void enter(Phase next) {
		phase = next;
		time = 0;
		tell();
	}

	private void think(Fighter fighter) {
		if (fighter.mind != null) {
			fighter.mind.tick();
		}
	}

	private void startRound() {
		round++;
		clock = ROUND_TICKS;
		winner = null;
		giveBack();
		stage.sweep(false);
		for (Fighter fighter : List.of(first, second)) {
			LivingEntity body = fighter.body;
			SpellEngine.renew(body);
			body.setHealth(HEALTH);
			fighter.touched = false;
			body.clearFire();
			body.setInvisible(false);
			place(body, spot(fighter == first ? -1 : 1), fighter == first ? -90 : 90);
			if (fighter.player != null) {
				// Neither hungry nor healing from being well fed.
				fighter.player.getFoodData().setFoodLevel(17);
				fighter.player.getFoodData().setSaturation(0);
			}
		}
		for (Fighter fighter : List.of(first, second)) {
			LivingEntity foe = other(fighter).body;
			CasterState state = SpellEngine.state(fighter.body);
			state.inArena = true;
			state.forcedTarget = foe;
			state.onlyHarms = foe;
			state.practising = practice != null;
			if (fighter.difficulty != null) {
				fighter.mind = new MageMind((Mannequin) fighter.body, foe, fighter.book, fighter.difficulty, null, 0);
				fighter.mind.onALine();
			}
			// Also gets the last winner and loser out of their poses.
			MagusNetworking.animate(fighter.body, "stance");
		}
		if (practice != null) {
			enter(Phase.INTRO); // only long enough for the camera to cut
			hold(false);
			enter(Phase.FIGHT);
			return;
		}
		hold(true);
		enter(Phase.INTRO);
	}

	/** Stops both of them from doing anything, or lets them go. */
	private void hold(boolean on) {
		for (Fighter fighter : List.of(first, second)) {
			hold(fighter, on);
		}
	}

	private static void hold(Fighter fighter, boolean on) {
		SpellEngine.state(fighter.body).held = on;
		SpellEngine.setRooted(fighter.body, on ? 100000 : 0);
	}

	private static void place(LivingEntity body, Vec3 at, float yaw) {
		if (body instanceof ServerPlayer player) {
			player.teleportTo(player.level(), at.x, at.y, at.z, Set.of(), yaw, 0, false);
		} else {
			body.snapTo(at.x, at.y, at.z, yaw, 0);
			body.setYHeadRot(yaw);
			body.setYBodyRot(yaw);
		}
		SpellEngine.impulse(body, Vec3.ZERO);
		body.resetFallDistance();
	}

	/** The computer's mages are held to the line exactly. Players hold themselves to it, and are only put back if they stray. */
	void keepToTheLine() {
		Vec3 centre = stage.centre();
		List<LivingEntity> bodies = new ArrayList<>(List.of(first.body, second.body));
		for (Fighter fighter : List.of(first, second)) {
			Mannequin decoy = SpellEngine.state(fighter.body).decoy;
			if (decoy != null) {
				bodies.add(decoy);
			}
		}
		for (LivingEntity body : bodies) {
			double reach = Stage.HALF_WIDTH + 0.2;
			boolean lost = Math.abs(body.getX() - centre.x) > reach + 0.8 || body.getY() < centre.y - 1.5 && finisher != Finisher.BURY;
			double x = Math.clamp(body.getX(), centre.x - reach, centre.x + reach);
			double y = lost ? Math.max(body.getY(), centre.y) : body.getY();
			if (body instanceof ServerPlayer player) {
				if (lost || Math.abs(body.getZ() - centre.z) > 1.5) {
					player.teleportTo(player.level(), x, y, centre.z, Set.of(), player.getYRot(), player.getXRot(), false);
				}
			} else if (lost || body.getZ() != centre.z) {
				body.setPos(x, y, centre.z);
				Vec3 motion = body.getDeltaMovement();
				body.setDeltaMovement(motion.x, motion.y, 0);
			}
		}
	}

	// ------------------------------------------------------------------ winning and losing

	/** @return whether the damage may go ahead */
	boolean allowDamage(LivingEntity victim, DamageSource source) {
		if (phase == Phase.FIGHT) {
			return true;
		}
		if (phase == Phase.FINISH && winner != null && victim == other(winner).body && source.getEntity() == winner.body) {
			begin(source);
		}
		return false;
	}

	/** Nobody dies in here. They are knocked out. */
	void onDeath(LivingEntity victim) {
		victim.setHealth(1);
		if (phase != Phase.FIGHT || practice != null) {
			return;
		}
		Fighter loser = fighter(victim);
		win(other(loser), false);
	}

	private void timeUp() {
		float one = first.body.getHealth();
		float two = second.body.getHealth();
		sound(net.minecraft.sounds.SoundEvents.BELL_BLOCK, 1.6F, 0.8F);
		if (Math.abs(one - two) < 0.05F) {
			banner(Component.translatable("arena.projectmagus.draw"), 0xC8C0D8, 50);
			hold(true);
			enter(Phase.KNOCKOUT);
		} else {
			win(one > two ? first : second, true);
		}
	}

	private void win(Fighter by, boolean onTime) {
		winner = by;
		by.wins++;
		Fighter loser = other(by);
		boolean over = by.wins >= WINS;
		SpellEngine.state(loser.body).comboSpent = true;
		if (over && !onTime) {
			// Out on their feet.
			SpellEngine.renew(loser.body);
			hold(loser, true);
			SpellEngine.state(by.body).inArena = true;
			banner(Component.translatable("arena.projectmagus.finish"), 0xFF4A3C, 46);
			sound(MagusSounds.VOID_COLLAPSE, 1.2F, 0.7F);
			enter(Phase.FINISH);
			return;
		}
		hold(true);
		boolean untouched = !by.touched && by.body.getHealth() >= HEALTH - 0.01F;
		banner(Component.translatable(onTime ? "arena.projectmagus.time" : untouched ? "arena.projectmagus.untouched" : "arena.projectmagus.knockout"), onTime ? 0xFFD27A : 0xFF5A48, 44);
		MagusNetworking.animate(loser.body, "knockout");
		MagusNetworking.animate(by.body, "victory");
		sound(MagusSounds.KICK_IMPACT, 1.3F, 0.7F);
		enter(Phase.KNOCKOUT);
	}

	private void begin(DamageSource source) {
		String by = source.typeHolder().unwrapKey().map(key -> key.identifier().getPath()).orElse("");
		finisher = !by.equals("strike") ? Finisher.JUDGEMENT : SpellEngine.state(winner.body).strike != null && SpellEngine.state(winner.body).strike.height == flopfleee.projectmagus.magic.Height.LOW ? Finisher.BURY : Finisher.SHATTER;
		finishedAt = other(winner).body.position();
		banner(Component.translatable("finisher.projectmagus." + finisher.name().toLowerCase(java.util.Locale.ROOT)), finisher == Finisher.JUDGEMENT ? 0xB9A0FF : finisher == Finisher.BURY ? 0xC58A5A : 0x9FE4FF, 32);
		enter(Phase.FINISHER);
	}

	/** Plays out whichever ending was chosen. */
	private void perform() {
		Fighter loser = other(winner);
		LivingEntity body = loser.body;
		ServerLevel level = stage.level();
		Vec3 middle = body.position().add(0, 1, 0);
		if (time == 1) {
			hold(winner, true);
			MagusNetworking.animate(winner.body, finisher == Finisher.JUDGEMENT ? "worldsplitter" : "titans_rise");
		}
		switch (finisher) {
			case SHATTER -> {
				if (time == 1) {
					sound(MagusSounds.FROST_CREEP, 1.6F, 0.9F);
					MagusNetworking.animate(body, "stone_form");
				}
				if (time < 34) {
					level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.PACKED_ICE.defaultBlockState()), body.getX(), body.getY() + time * 0.055, body.getZ(), 7, 0.28, 0.1, 0.28, 0.02);
					level.sendParticles(ParticleTypes.SNOWFLAKE, middle.x, middle.y, middle.z, 3, 0.5, 0.8, 0.5, 0.02);
				} else if (time == 34) {
					body.setInvisible(true);
					sound(MagusSounds.FROST_SHATTER, 2, 0.8F);
					sound(MagusSounds.KICK_IMPACT, 1.4F, 0.8F);
					level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.PACKED_ICE.defaultBlockState()), middle.x, middle.y, middle.z, 220, 0.35, 0.7, 0.35, 0.6);
					level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BLUE_ICE.defaultBlockState()), middle.x, middle.y, middle.z, 120, 0.3, 0.6, 0.3, 0.9);
					MagusNetworking.effect(level, FxKind.BREAKER, null, middle, Vec3.ZERO, 1);
				}
			}
			case BURY -> {
				if (time == 1) {
					sound(MagusSounds.TITAN_RUMBLE, 1.8F, 0.8F);
					MagusNetworking.animate(body, "puppet");
				}
				if (time < 40) {
					level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, level.getBlockState(net.minecraft.core.BlockPos.containing(finishedAt).below())), finishedAt.x, finishedAt.y + 0.1, finishedAt.z, 16, 0.6, 0.1, 0.5, 0.2);
					level.sendParticles(ParticleTypes.SOUL, finishedAt.x, finishedAt.y + 0.2, finishedAt.z, 2, 0.6, 0.2, 0.4, 0.03);
					move(body, finishedAt.subtract(0, Math.max(0, time - 6) * 0.065, 0));
				} else if (time == 40) {
					body.setInvisible(true);
					sound(MagusSounds.TITAN_ERUPT, 1.6F, 0.7F);
					MagusNetworking.effect(level, FxKind.BREAKER, null, finishedAt, Vec3.ZERO, 1);
				} else {
					move(body, finishedAt.subtract(0, 2.2, 0));
				}
			}
			case JUDGEMENT -> {
				if (time == 1) {
					sound(MagusSounds.STORM_CHARGE, 1.8F, 0.9F);
					MagusNetworking.animate(body, "puppet");
				}
				double rise = Math.min(1, time / 34.0);
				Vec3 up = finishedAt.add(0, 5.2 * rise * rise * (3 - 2 * rise), 0);
				move(body, up);
				if (time < 46) {
					level.sendParticles(ParticleTypes.END_ROD, middle.x, middle.y, middle.z, 3, 0.6, 0.9, 0.6, 0.02);
				}
				if (time == 40 || time == 43 || time == 46) {
					// Three strokes of lightning, the last of which leaves nothing behind.
					MagusNetworking.effect(level, FxKind.STORM_IMPACT, null, finishedAt, Vec3.ZERO, time == 46 ? 1 : 0.5F);
					net.minecraft.world.entity.LightningBolt bolt = net.minecraft.world.entity.EntityTypes.LIGHTNING_BOLT.create(level, net.minecraft.world.entity.EntitySpawnReason.TRIGGERED);
					if (bolt != null) {
						bolt.snapTo(up.add((time - 43) * 0.3, -0.5, 0));
						bolt.setVisualOnly(true);
						bolt.addTag("projectmagus.fighter");
						level.addFreshEntity(bolt);
					}
					sound(MagusSounds.STORM_STRIKE, 1.6F, 1.2F - (time - 40) * 0.05F);
				}
				if (time == 46) {
					body.setInvisible(true);
					level.sendParticles(ParticleTypes.END_ROD, middle.x, middle.y, middle.z, 160, 0.4, 0.8, 0.4, 0.35);
					level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, middle.x, middle.y, middle.z, 90, 0.3, 0.7, 0.3, 0.2);
				}
			}
		}
		if (time >= FINISHER_TICKS) {
			finale();
		}
	}

	private static void move(LivingEntity body, Vec3 to) {
		body.resetFallDistance();
		if (body instanceof ServerPlayer player) {
			player.connection.teleport(to.x, to.y, to.z, player.getYRot(), player.getXRot());
		} else {
			body.setPos(to);
		}
		body.setDeltaMovement(Vec3.ZERO);
	}

	private void finale() {
		Fighter best = first.wins == second.wins ? null : first.wins > second.wins ? first : second;
		hold(true);
		if (best == null) {
			banner(Component.translatable("arena.projectmagus.stalemate"), 0xC8C0D8, 100);
		} else {
			banner(Component.translatable("arena.projectmagus.wins", best.name), 0xFFD27A, 100);
			MagusNetworking.animate(best.body, "victory");
			sound(MagusSounds.DAWN_BURST, 1.2F, 0.9F);
		}
		enter(Phase.OVER);
	}

	@Override
	public void finish() {
		if (done) {
			return;
		}
		done = true;
		if (practice != null) {
			practice.finish();
		}
		giveBack();
		stage.close();
		for (Fighter fighter : List.of(first, second)) {
			if (fighter.player == null) {
				fighter.body.discard();
				continue;
			}
			SpellEngine.renew(fighter.body);
			SpellEngine.state(fighter.body).breaker = 0;
			fighter.body.setInvisible(false);
			for (Holder<Attribute> attribute : List.of(Attributes.MAX_HEALTH, Attributes.ARMOR, Attributes.ARMOR_TOUGHNESS, Attributes.KNOCKBACK_RESISTANCE)) {
				fighter.body.getAttribute(attribute).removeModifier(RULES);
			}
		}
		for (ServerPlayer player : audience()) {
			if (player.hasDisconnected() || player.isRemoved()) {
				continue; // their ticket is saved with them, and gets them home next time
			}
			MagusNetworking.send(player, MagusNetworking.Arena.OFF);
			ReturnTicket.redeem(player);
			if (phase == Phase.OVER && again != null) {
				player.sendSystemMessage(Component.translatable("arena.projectmagus.again").withStyle(style -> style.withColor(ChatFormatting.LIGHT_PURPLE).withUnderlined(true).withClickEvent(new ClickEvent.RunCommand(again))));
			}
		}
	}

	/** Anything a player dropped in here goes back in their pocket before the stage is cleared. */
	private void giveBack() {
		for (ItemEntity item : stage.level().getEntitiesOfClass(ItemEntity.class, stage.bounds())) {
			for (ServerPlayer player : audience()) {
				if (item.getOwner() == player && player.getInventory().add(item.getItem())) {
					item.discard();
				}
			}
		}
	}

	// ------------------------------------------------------------------ telling people about it

	private void tell() {
		boolean started = phase != Phase.LOADING;
		for (ServerPlayer player : audience()) {
			boolean still = phase != Phase.FIGHT && !(phase == Phase.FINISH && winner.body == player);
			MagusNetworking.send(player, new MagusNetworking.ArenaScore(phase.ordinal(), practice != null ? -1 : started ? clock : ROUND_TICKS, first.wins, second.wins, still));
		}
	}

	private void banner(Component text, int colour, int ticks) {
		for (ServerPlayer player : audience()) {
			MagusNetworking.send(player, new MagusNetworking.ArenaBanner(text, colour, ticks));
		}
	}

	private void sound(net.minecraft.sounds.SoundEvent sound, float volume, float pitch) {
		MagusSounds.play(stage.level(), stage.centre().add(0, 2, 0), sound, volume * 1.5F, pitch);
	}

	// ------------------------------------------------------------------ a bout like any other

	@Override
	public boolean involves(LivingEntity entity) {
		return fighter(entity) != null;
	}

	@Override
	public boolean watchedBy(ServerPlayer player) {
		return player == viewer;
	}

	@Override
	public void onCast(CasterState state) {
		Fighter caster = fighter(state.caster);
		if (caster != null && other(caster).mind != null) {
			other(caster).mind.onFoeCast(state);
		}
		if (practice != null && caster == first) {
			practice.provoked();
		}
	}

	@Override
	public void onStrike(CasterState state, Strikes.Kind kind) {
		Fighter caster = fighter(state.caster);
		if (caster != null && other(caster).mind != null) {
			other(caster).mind.onFoeStrike(kind);
		}
		if (practice != null && caster == first) {
			practice.provoked();
		}
	}
}
