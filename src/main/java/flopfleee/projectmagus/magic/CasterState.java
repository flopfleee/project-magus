package flopfleee.projectmagus.magic;

import flopfleee.projectmagus.entity.BladeEntity;
import flopfleee.projectmagus.entity.ChainEntity;
import flopfleee.projectmagus.entity.SoulEntity;
import flopfleee.projectmagus.entity.StormEntity;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.phys.Vec3;

/** Short-lived casting state for one entity. Lives on the server only and is never saved. */
public class CasterState {
	public final LivingEntity caster;
	public float mana;
	public float maxMana = 100.0F;
	public final int[] cooldowns = new int[Spell.ALL.length];

	/** The spell being cast right now, or null. */
	public Spell casting;
	public int castTick;
	public LivingEntity target;
	public Vec3 aim = Vec3.ZERO;
	public Vec3 anchor = Vec3.ZERO;
	public Vec3 moveInput = Vec3.ZERO;
	public boolean landed;
	/** The level of the spell being cast, or the last one cast. See {@link SpellTier#level}. */
	public int castLevel = 1;
	public final List<SoulEntity> souls = new ArrayList<>();
	public StormEntity storm;

	/** A key pressed slightly too early is remembered and fired as soon as it becomes legal. */
	public Spell buffered;
	public int bufferTicks;
	public Vec3 bufferedMove = Vec3.ZERO;

	public int stagger;
	/** When they stop counting as being in a fight with a person, by their own clock. */
	public int foughtPerson;
	/** When the First Hand is next good for anything. */
	public int slagAgain;
	/** Ticks for which they leave something burning behind them. */
	public int embers;
	/** The clash they are in the middle of, and how many times a second they press if it is up to the computer. */
	public flopfleee.projectmagus.entity.ClashEntity clash;
	public float mash = 5.5F;
	public int invulnerable;
	public int rooted;
	public int featherFall;
	/** How close their school's ultimate is, out of {@link School#FULL}. */
	public float fervour;
	/** The last thing they started casting. */
	public Spell lastCast;
	/** Extra ticks on the end of the spell being cast. */
	public int longer;
	/** Something Devour has eaten and not brought back up yet. */
	public Spell devoured;
	/** Ticks until a hollow heart can refuse again. */
	public int hollow;
	/** Ticks until whatever comes for them at 100 corruption will come again. */
	public int sated;
	/** What the spell being cast used up, and for True Name, whether it had the right name on it. */
	public net.minecraft.world.item.ItemStack prop = net.minecraft.world.item.ItemStack.EMPTY;
	public boolean named;
	/** Where Fire Eater's fire came from, and whether it was the blue kind. */
	public Vec3 fireFrom = Vec3.ZERO;
	public boolean soulFire;
	/** A caught spell, for those without an inventory to keep the bottle in. */
	public Spell bottled;
	/** Set when the Aegis drinks a blast. The next attack hits harder. */
	public boolean empowered;
	/** True while the current attack is spending that charge. */
	public boolean empoweredCast;

	/** Overrides target finding. Used by the scripted duel and by tests. */
	public LivingEntity forcedTarget;
	/** If set, their spells pass harmlessly through everyone else. Keeps computer-run fights off bystanders. */
	public LivingEntity onlyHarms;
	/** Multiplies the damage they deal. */
	public float power = 1;
	/** Multiplies how fast their mana comes back. */
	public float manaRegen = 1;
	/** Ticks left of not being thrown by an explosion that a ward stopped. */
	public int blastProof;
	/** The chain this caster is dragging someone with, or null. */
	public ChainEntity chain;
	/** Spectral blades still waiting to be thrown. */
	public final List<BladeEntity> blades = new ArrayList<>();
	/** The false self left behind by Phantom Double, or null. */
	public Mannequin decoy;
	public int decoyTicks;

	/** Ticks left in which a landed hit lets the next attack skip the current recovery. */
	public int hitConfirm;

	// What has recently been done to this entity, for combos, juggles and wall slams.
	public LivingEntity comboBy;
	public int comboHits;
	public float comboWeight;
	public float comboDamage;
	public int comboTimer;
	/** How long the combo has gone on, and for how much of it they could have acted from the ground. */
	public int comboTime;
	public int comboFree;
	/** They have been held for as long as anyone may be. Nothing more connects until they are back on their feet. */
	public boolean comboSpent;
	/** What has already launched them in this combo. */
	public final Set<String> launchers = new HashSet<>();
	/** Fills as they are hurt. At 100 they can break out of anything, once. */
	public float breaker;

	/** The hand strike in progress, or null. See {@link Strikes}. */
	public Strikes.Kind strike;
	public int strikeTick;
	public boolean strikeLanded;
	/** Whether the strike has had its one chance to hit. */
	public boolean strikeThrown;
	public int strikeStep;
	public LivingEntity strikeVictim;
	public int strikeBuffer;
	/** What was held with the strike that is waiting its turn. */
	public Strikes.Press strikePress = new Strikes.Press(false, false, false, false, false);
	/** Ticks left of a computer mage blocking, and whether it is crouching to do it. */
	public int guardTicks;
	public boolean guardLow;
	/** Whether a player is holding their block button. */
	public boolean blocking;
	/** The block being shown: 0 none, 1 standing, 2 crouching, -1 recoiling. */
	public int guardPose;
	public int guardPoseTicks;
	/** The last spell that was blocked, so it only gets a little damage through once. */
	public String blockedSpell = "";
	public int blockedAt;
	/** Who they have hold of in a throw, and how long until it goes. */
	public LivingEntity grabbing;
	public LivingEntity grabbedBy;
	public int grabTicks;
	/** Ticks left in which hitting a wall or the floor hurts. */
	public int hurled;
	public LivingEntity hurledBy;
	public Vec3 hurlMotion = Vec3.ZERO;
	public Vec3 lastPos;
	public int slamCooldown;
	public int stasis;
	/** Ticks left in which they can't start an attack. */
	public int hush;
	/** Ticks left of being stuck in stopped time, who stopped it, and what they have done meanwhile. */
	public int frozen;
	public LivingEntity frozenBy;
	public float banked;
	/** Standing in an enemy's Inner Sanctum, where mana doesn't come back. */
	public boolean smothered;

	/** Where they were and how healthy, once a tick, newest first. For Borrowed Time. */
	public final Deque<Moment> past = new ArrayDeque<>();
	/** Level of the spell that threw them. At 3, the wall they hit gives way. */
	public int hurledLevel = 1;
	/** Ticks until the spare Blink from Double Step is back. */
	public int spareBlink;
	/** Ticks until Last Breath can save them again. */
	public int lastBreath;
	public float unbankedXp;

	public boolean freeCasting;
	/** In a 2D match, where strikes work whatever is in the hand. */
	public boolean inArena;
	// What a 2D match adds. See Ringcraft.
	public float stamina = Ringcraft.STAMINA;
	public int staminaRest;
	/** Ran until there was nothing left. No more running until a bar has come back. */
	public boolean winded;
	/** For the computer, which has no sprint key. */
	public boolean running;
	public int dashTicks;
	/** The super meter, up to three bars. */
	public float meter;
	/** A jump the computer is part-way through, and how fast it goes sideways. */
	public boolean arcing;
	public double arc;
	public int arcTicks;
	/** Knocked into the air, and going to land on their back. */
	public boolean tumbling;
	public int tumbleTicks;
	public boolean tumbleShown;
	public boolean leftGround;
	public boolean hardFall;
	public Ringcraft.Fall fall = Ringcraft.Fall.NONE;
	public int fallTicks;
	/** The round is lost: once they are down, they stay there. */
	public boolean beaten;
	/** Ticks left in which a hit would bounce them off the floor, and whether one already has. */
	public int bounceTicks;
	public boolean bounced;
	/** Ticks since they last pressed strike while off their feet. */
	public int sincePressed = 100;
	/** For the computer: how much longer to stay down than it has to. */
	public int wakeDelay;
	/** What they pressed on the floor, to come out as soon as they are up. */
	public Spell wakeSpell;
	public Vec3 wakeMove = Vec3.ZERO;
	public Strikes.Press wakePress;
	public int wakeTicks;
	/** Ticks left of being stuck behind a block that has just been hit. */
	public int blockstun;
	public int sinceBlocked = 100;
	/** Whether the strike in progress met a block, and how much longer the string counts on that. */
	public boolean strikeBlocked;
	public int blockedString;
	public boolean throwBack;
	/** Hits they can take without being stopped. */
	public int armour;
	/** True while armour is taking a hit, so that the damage doesn't interrupt them after all. */
	public boolean shrugging;
	public boolean enhanceNext;
	public Spell enhanced;
	public int enhancedTicks;
	public int superTick;
	public boolean superThrown;
	public LivingEntity superVictim;
	/** On a practice stage, where nothing earns any levels. */
	public boolean practising;
	/** Between rounds: can't start anything at all. */
	public boolean held;
	public boolean dirty = true;

	/** One tick of someone's past. */
	public record Moment(Vec3 position, float health) {
	}

	public CasterState(LivingEntity caster) {
		this.caster = caster;
		this.mana = maxMana;
	}

	public boolean inWindup() {
		return casting != null && castTick < casting.windup;
	}

	public boolean inRecovery() {
		return casting != null && castTick >= casting.windup + casting.active + longer;
	}

	public void clearCooldowns() {
		Arrays.fill(cooldowns, 0);
		dirty = true;
	}
}
