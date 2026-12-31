package flopfleee.projectmagus.magic;

import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.entity.UltimateEntity;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;

/** Casting the four ultimates, and who has one going. What they do is in {@link UltimateEntity}. */
public final class Ultimates {
	private static final Map<UUID, UltimateEntity> GOING = new HashMap<>();

	private Ultimates() {
	}

	/** The ultimate someone has going, or null. */
	public static UltimateEntity of(LivingEntity mage) {
		UltimateEntity ultimate = mage == null ? null : GOING.get(mage.getUUID());
		if (ultimate != null && (ultimate.isRemoved() || !ultimate.isLive() || ultimate.level() != mage.level())) {
			GOING.remove(mage.getUUID());
			return null;
		}
		return ultimate;
	}

	private static UltimateEntity of(LivingEntity mage, Spell spell) {
		UltimateEntity ultimate = of(mage);
		return ultimate != null && ultimate.spell() == spell ? ultimate : null;
	}

	static UltimateEntity flame(LivingEntity mage) {
		return of(mage, Spell.LIVING_FLAME);
	}

	static UltimateEntity dark(LivingEntity mage) {
		return of(mage, Spell.LIGHTS_OUT);
	}

	static UltimateEntity hour(LivingEntity mage) {
		return of(mage, Spell.STOLEN_HOUR);
	}

	static UltimateEntity deck(LivingEntity mage) {
		return of(mage, Spell.FULL_DECK);
	}

	/** Whether someone can't be seen by the one looking for them. */
	public static boolean hidden(LivingEntity mage, LivingEntity from) {
		UltimateEntity dark = dark(mage);
		return dark != null && dark.hides(from);
	}

	static void release(CasterState s) {
		ServerLevel level = (ServerLevel) s.caster.level();
		UltimateEntity ultimate = new UltimateEntity(level, s.casting, s.caster);
		GOING.put(s.caster.getUUID(), ultimate);
		level.addFreshEntity(ultimate);
		MagusSounds.play(level, s.caster.position(), MagusSounds.of(s.casting, true), 2.6F, 1);
		s.dirty = true;
	}

	/** Every cast while the cards are out throws a few. */
	static void cast(CasterState s) {
		UltimateEntity deck = deck(s.caster);
		if (deck != null && !s.casting.isUltimate()) {
			deck.deal(3);
		}
		UltimateEntity dark = dark(s.caster);
		if (dark != null && s.casting.kind == SpellKind.ASSAULT) {
			dark.reveal(14);
		}
	}

	/** Whether being a fire gets them out of dying. */
	static boolean rises(LivingEntity mage) {
		UltimateEntity flame = flame(mage);
		return flame != null && flame.rise();
	}

	static void clear() {
		GOING.clear();
	}
}
