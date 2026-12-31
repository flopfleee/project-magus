package flopfleee.projectmagus.magic;

import com.mojang.serialization.Codec;
import flopfleee.projectmagus.ProjectMagus;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Who taught you. A mage belongs to one school at a time: its own spells come easier to them, it changes how the rest of
 * their magic behaves in one small way, and it has one enormous spell that nobody else can cast.
 */
public enum School {
	CINDER(0xFF6A2A, Spell.LIVING_FLAME, Spell.EMBER_LASH, Spell.METEOR_DIVE, Spell.WYRMFIRE, Spell.PHOENIX_RISE, Spell.SUNSPEAR, Spell.DAWNFLARE, Spell.STARFALL, Spell.FIRE_EATER, Spell.SKYBREAKER),
	SHADOW(0x8A6CFF, Spell.LIGHTS_OUT, Spell.SOUL_SWARM, Spell.OSSUARY_WALL, Spell.VOID_STAR, Spell.REAPERS_CRESCENT, Spell.GRAVE_HANDS, Spell.RAVEN_FORM, Spell.PHANTOM_DOUBLE, Spell.SHADOW_SWIM, Spell.SHADOW_HOUNDS, Spell.RIFT_STRIKE, Spell.HUSH),
	TIME(0xE6C060, Spell.STOLEN_HOUR, Spell.BLINK, Spell.STASIS, Spell.BORROWED_TIME, Spell.TRADING_PLACES, Spell.DOORWAYS, Spell.UPSIDE_DOWN, Spell.UNMAKING, Spell.INNER_SANCTUM, Spell.COUNTERSPELL, Spell.GOLDEN_THREAD, Spell.MOON_CHAKRAM),
	STREET(0x4FD08A, Spell.FULL_DECK, Spell.SALT_CIRCLE, Spell.BOTTLED_SPELL, Spell.TRUE_NAME, Spell.LAST_CANDLE, Spell.WINGS_OF_WAX, Spell.BAD_PENNY, Spell.SPILT_INK, Spell.SYMPATHY, Spell.PUPPET_STRINGS, Spell.ECHO_OF_PAIN, Spell.DAMOCLES);

	public static final School[] ALL = values();
	/** What changing your mind costs, in vanilla levels. The first one is free. */
	public static final int CHANGE = 10;
	/** How full the ultimate has to be. */
	public static final float FULL = 100;
	private static final String BARE = ":bare";

	public final int colour;
	public final Spell ultimate;
	public final Set<Spell> spells;

	/** Which school someone is in, and whether they would rather not wear the robes. Everyone can see it. */
	private static final AttachmentType<String> TYPE = AttachmentRegistry.<String>builder()
			.persistent(Codec.STRING)
			.copyOnDeath()
			.syncWith(ByteBufCodecs.STRING_UTF8, AttachmentSyncPredicate.all())
			.buildAndRegister(ProjectMagus.id("school"));

	School(int colour, Spell ultimate, Spell... spells) {
		this.colour = colour;
		this.ultimate = ultimate;
		this.spells = EnumSet.copyOf(java.util.List.of(spells));
	}

	public static School of(Entity entity) {
		String id = entity == null ? null : entity.getAttached(TYPE);
		if (id == null) {
			return null;
		}
		id = id.replace(BARE, "");
		for (School school : ALL) {
			if (school.id().equals(id)) {
				return school;
			}
		}
		return null;
	}

	public static boolean robed(Entity entity) {
		String id = entity.getAttached(TYPE);
		return id != null && !id.endsWith(BARE);
	}

	/** @param school null to leave without joining another */
	public static void set(Entity entity, School school, boolean robes) {
		if (school == null) {
			entity.removeAttached(TYPE);
		} else {
			entity.setAttached(TYPE, school.id() + (robes ? "" : BARE));
		}
	}

	public String id() {
		return name().toLowerCase(Locale.ROOT);
	}

	public Component title() {
		return Component.translatable("school.projectmagus." + id());
	}

	public Component text(String part) {
		return Component.translatable("school.projectmagus." + id() + "." + part);
	}

	public Identifier emblem() {
		return ProjectMagus.id("textures/school/" + id() + ".png");
	}

	public static void init() {
	}

	// ------------------------------------------------------------------ what it does for you

	/** What a spell costs them, as a share of what it costs anybody else. */
	static float price(LivingEntity caster, Spell spell) {
		School school = of(caster);
		if (school == null) {
			return 1;
		}
		return (school.spells.contains(spell) ? 0.8F : 1) * (school == TIME && spell.kind == SpellKind.MOTION ? 0.6F : 1);
	}

	/** How long before they can cast it again, likewise. */
	static float wait(LivingEntity caster) {
		return of(caster) == TIME ? 0.88F : 1;
	}

	/** How much harder one of their spells hits. */
	static float might(LivingEntity caster, LivingEntity victim, Spell spell) {
		School school = of(caster);
		if (school == null || spell == null) {
			return 1;
		}
		float scale = school.spells.contains(spell) ? 1.08F : 1;
		if (school == CINDER && victim.isOnFire()) {
			scale *= 1.12F;
		}
		if (school == SHADOW && behind(caster, victim)) {
			scale *= Ultimates.dark(caster) != null ? 1.4F : 1.2F;
		}
		if (Ultimates.flame(caster) != null) {
			scale *= 1.25F;
		}
		return scale;
	}

	static boolean behind(LivingEntity caster, LivingEntity victim) {
		Vec3 to = caster.position().subtract(victim.position()).multiply(1, 0, 1);
		return to.lengthSqr() > 0.01 && to.normalize().dot(Vec3.directionFromRotation(0, victim.getYRot())) < -0.25;
	}

	static float regen(LivingEntity caster) {
		return of(caster) == SHADOW && caster.level().getMaxLocalRawBrightness(caster.blockPosition()) <= 7 ? 1.3F : 1;
	}

	/** A spell of theirs has landed. */
	static void landed(LivingEntity caster, LivingEntity victim, Spell spell, float damage) {
		if (of(caster) == CINDER && spell != null) {
			victim.igniteForSeconds(3);
		}
		charge(caster, damage * 1.6F);
		charge(victim, damage);
	}

	/** Fills the ultimate a little. */
	static void charge(LivingEntity mage, float amount) {
		if (of(mage) == null) {
			return;
		}
		CasterState state = SpellEngine.state(mage);
		if (Ultimates.of(mage) == null) { // not while one is going
			state.fervour = Math.min(FULL, state.fervour + amount * (Damnation.has(mage, Sin.VANITY) ? 1.25F : 1));
			state.dirty = true;
		}
	}

	/** Street mages have a way of finding the thing still in their pocket. */
	static boolean spares(LivingEntity caster) {
		return of(caster) == STREET && (Ultimates.deck(caster) != null || caster.getRandom().nextFloat() < 0.4F);
	}
}
