package flopfleee.projectmagus.client.hud;

import flopfleee.projectmagus.client.anim.MagusAnimations;
import flopfleee.projectmagus.client.fx.FxWorld;
import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.net.MagusNetworking;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;

/** What this client currently knows: its own mana and cooldowns, who is casting nearby, and what is aimed at it. */
public final class ClientMagic {
	/** A spell someone has started casting at this player. */
	public static final class Threat {
		public final int caster;
		public final Spell spell;
		public final int total;
		public int left;
		/** What to do about it. */
		public final List<Spell> answers;

		Threat(int caster, Spell spell, int total) {
			this(caster, spell, total, spell.counters());
		}

		Threat(int caster, Spell spell, int total, List<Spell> answers) {
			this.answers = answers;
			this.caster = caster;
			this.spell = spell;
			this.total = Math.max(1, total);
			this.left = this.total;
		}
	}

	/** One cast, played back tick by tick on the frame meter. */
	public static final class Meter {
		public final Spell spell;
		public int tick;
		public boolean broken;

		Meter(Spell spell) {
			this.spell = spell;
		}
	}

	private static final class Aura {
		final int caster;
		final Spell spell;
		int tick;

		Aura(int caster, Spell spell) {
			this.caster = caster;
			this.spell = spell;
		}
	}

	public static float mana;
	public static float manaOld;
	public static float maxMana = 100;
	public static int stagger;
	/** Ticks left of being silenced. */
	public static int hush;
	public static boolean empowered;
	public static boolean holding;
	/** Whether someone has a combo going on you, and how full your breaker is, out of 100. */
	public static boolean caught;
	public static float breaker;
	/** How close the school's ultimate is. */
	public static float fervour;
	/** What Devour has in it, or null. */
	public static Spell devoured;
	public static int comboHits;
	public static float comboDamage;
	/** Ticks since the last hit of the combo. */
	public static int comboAge = 1000;
	public static int[] cooldowns = new int[Spell.ALL.length];
	public static final List<Threat> THREATS = new ArrayList<>();
	/** The live frame meter: switched on from the grimoire, and forgotten when you close the game. */
	public static boolean showMeter;
	/** Whether there is fire near enough to pick up. */
	public static boolean fireNear;
	public static Meter ownMeter;
	public static Meter foeMeter;
	private static int foe;
	private static final List<Aura> AURAS = new ArrayList<>();
	/** Ticks since each slot's spell became ready again, for a small flash. */
	public static final int[] READY_FLASH = new int[Spell.ALL.length];

	private ClientMagic() {
	}

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(ClientMagic::tick);
	}

	/** Whether they have already pushed off one since they were last on the ground, and whether they have let go of jump since. */
	private static boolean leapt, released;

	/** Somebody in the right boots, in the air, over a bit of shadow. */
	private static void leap(Minecraft minecraft) {
		var player = minecraft.player;
		if (player == null) {
			return;
		}
		boolean jump = minecraft.options.keyJump.isDown();
		if (player.onGround() || player.isInWater() || player.isInLava() || player.onClimbable() || player.isPassenger()) {
			leapt = released = false;
			return;
		}
		if (!jump) {
			released = true;
		} else if (released && !leapt && !player.getAbilities().flying && !player.isFallFlying() && !flopfleee.projectmagus.client.arena.Fight2D.active()
				&& flopfleee.projectmagus.gear.Wear.of(player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.FEET)) == flopfleee.projectmagus.gear.Wear.SHADOWSTEPS
				&& flopfleee.projectmagus.gear.Knacks.shadow(player.level(), player.position()) != null) {
			leapt = true;
			var moving = player.getDeltaMovement();
			player.setDeltaMovement(moving.x * 1.25, 0.58, moving.z * 1.25);
			player.resetFallDistance();
			net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(flopfleee.projectmagus.net.MagusNetworking.ShadowLeap.LEAP);
		}
	}

	private static void tick(Minecraft minecraft) {
		if (minecraft.level == null) {
			THREATS.clear();
			AURAS.clear();
			cooldowns = new int[Spell.ALL.length];
			return;
		}
		if (minecraft.isPaused()) {
			return;
		}
		manaOld = mana;
		leap(minecraft);
		fireNear = minecraft.player != null && (minecraft.player.isOnFire() || flopfleee.projectmagus.magic.Props.fire(minecraft.player) != null);
		for (Meter meter : new Meter[] {ownMeter, foeMeter}) {
			if (meter != null && !(meter.broken && meter.tick < meter.spell.totalTicks())) {
				meter.tick++;
			}
		}
		comboAge++;
		for (int i = 0; i < cooldowns.length; i++) {
			if (READY_FLASH[i] > 0) {
				READY_FLASH[i]--;
			}
			if (cooldowns[i] > 0 && --cooldowns[i] == 0) {
				READY_FLASH[i] = 8;
			}
		}
		if (stagger > 0) {
			stagger--;
		}
		if (hush > 0) {
			hush--;
		}
		THREATS.removeIf(threat -> --threat.left <= -4 || minecraft.level.getEntity(threat.caster) == null);
		AURAS.removeIf(aura -> {
			Entity caster = minecraft.level.getEntity(aura.caster);
			if (caster == null) {
				return true;
			}
			FxWorld.castAura(caster, aura.spell, aura.tick);
			return ++aura.tick > aura.spell.windup + (aura.spell == Spell.METEOR_DIVE ? 12 : 0);
		});
	}

	/** How many casts' worth of what a spell uses up they have, or -1 if it uses nothing up, or nothing they would miss. */
	public static int supply(net.minecraft.world.entity.player.Player player, Spell spell) {
		if (flopfleee.projectmagus.client.arena.Fight2D.active() || !flopfleee.projectmagus.magic.Props.isObjectSpell(spell)) {
			return -1;
		}
		if (spell == Spell.FIRE_EATER) {
			return fireNear ? -1 : 0;
		}
		return player.hasInfiniteMaterials() ? -1 : flopfleee.projectmagus.magic.Props.left(player, spell);
	}

	public static void onStatus(MagusNetworking.Status status) {
		mana = status.mana();
		maxMana = status.maxMana();
		stagger = status.stagger();
		hush = status.hush();
		empowered = status.empowered();
		holding = status.holding();
		caught = status.combo();
		breaker = status.breaker();
		fervour = status.fervour();
		devoured = Spell.byIndex(status.devoured());
		if (status.cooldowns().length == cooldowns.length) {
			cooldowns = status.cooldowns();
		}
	}

	public static void onCombo(MagusNetworking.Combo combo) {
		comboHits = combo.hits();
		comboDamage = combo.damage();
		comboAge = 0;
	}

	public static void onCast(MagusNetworking.CastStarted cast) {
		Minecraft minecraft = Minecraft.getInstance();
		Spell spell = Spell.byIndex(cast.spell());
		if (minecraft.level == null || spell == null) {
			return;
		}
		Entity caster = minecraft.level.getEntity(cast.caster());
		if (minecraft.player != null && cast.caster() == minecraft.player.getId()) {
			ownMeter = new Meter(spell);
		} else if (caster != null && minecraft.player != null && caster.distanceTo(minecraft.player) < 40) {
			foeMeter = new Meter(spell);
			foe = cast.caster();
		}
		if (caster != null) {
			int longer = flopfleee.projectmagus.client.fx.PropFx.longer(caster, spell);
			MagusAnimations.play(caster, spell.id() + (longer >= spell.active && longer > 0 ? "_longest" : longer > 0 ? "_long" : ""));
			flopfleee.projectmagus.client.fx.PropFx.begin(caster, spell);
			// A new cast replaces the old one, along with whatever it was threatening.
			AURAS.removeIf(aura -> aura.caster == cast.caster());
			AURAS.add(new Aura(cast.caster(), spell));
		}
		if (minecraft.player != null && cast.target() == minecraft.player.getId() && cast.caster() != minecraft.player.getId()) {
			THREATS.removeIf(threat -> threat.caster == cast.caster() && threat.spell == spell);
			THREATS.add(new Threat(cast.caster(), spell, cast.ticksToImpact()));
		}
	}

	/** Warns about something that isn't quite a cast, such as a ritual lashing out. */
	public static void warn(int source, Spell spell, int ticks, List<Spell> answers) {
		THREATS.add(new Threat(source, spell, ticks, answers));
	}

	/** A broken cast is no longer a threat. */
	public static void onInterrupted(int caster) {
		if (ownMeter != null && Minecraft.getInstance().player != null && caster == Minecraft.getInstance().player.getId()) {
			ownMeter.broken = true;
		} else if (foeMeter != null && caster == foe) {
			foeMeter.broken = true;
		}
		THREATS.removeIf(threat -> threat.caster == caster);
		AURAS.removeIf(aura -> aura.caster == caster);
	}
}
