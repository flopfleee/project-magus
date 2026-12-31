package flopfleee.projectmagus.magic;

import flopfleee.projectmagus.entity.MythicEntity;
import flopfleee.projectmagus.item.RelicItem;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Mythic spells are more than flesh can carry. They are never learnt: each lives in a relic, made in a
 * {@link flopfleee.projectmagus.ritual.RitualEntity ritual}, and works only while that relic is held.
 */
public final class Mythics {
	private Mythics() {
	}

	/** The relic of this spell in either hand, or an empty stack. */
	public static ItemStack relic(LivingEntity caster, Spell spell) {
		if (caster instanceof Titan) {
			return new ItemStack(flopfleee.projectmagus.item.MagusItems.RELICS.get(spell)); // it is what the relics were made to stand in for
		}
		for (InteractionHand hand : InteractionHand.values()) {
			ItemStack stack = caster.getItemInHand(hand);
			if (stack.getItem() instanceof RelicItem relic && relic.spell == spell) {
				return stack;
			}
		}
		return ItemStack.EMPTY;
	}

	/** What happens to anyone who tries it bare-handed, or lets go half way. */
	static void burn(CasterState state) {
		ServerLevel level = (ServerLevel) state.caster.level();
		SpellEngine.interrupt(state, 20);
		SpellEngine.strike(null, state.caster, null, "backlash", 6, new Vec3(0, 0.3, 0));
		flopfleee.projectmagus.MagusSounds.play(level, state.caster.position(), flopfleee.projectmagus.MagusSounds.of(Spell.UNMAKING, true), 0.7F, 1.6F);
	}

	static void start(CasterState s) {
		ServerLevel level = (ServerLevel) s.caster.level();
		if (s.casting == Spell.WILD_HUNT) {
			for (int i = 0; i < MythicEntity.RIDERS; i++) {
				level.addFreshEntity(new MythicEntity(level, s.casting, s.caster, i - (MythicEntity.RIDERS - 1) / 2F));
			}
		} else {
			level.addFreshEntity(new MythicEntity(level, s.casting, s.caster, 0));
		}
	}

	static void release(CasterState s) {
		for (MythicEntity magic : of(s.caster, s.casting, 32)) {
			magic.begin();
		}
	}

	private static java.util.List<MythicEntity> of(LivingEntity owner, Spell spell, double range) {
		return owner.level().getEntitiesOfClass(MythicEntity.class, new AABB(owner.position(), owner.position()).inflate(range), e -> e.spell() == spell && e.getOwner() == owner);
	}

	static MythicEntity colossus(LivingEntity owner) {
		return of(owner, Spell.COLOSSUS, 3).stream().filter(MythicEntity::isLive).findFirst().orElse(null);
	}

	/** Whether the hit goes into a colossus, or into a stopped moment, instead of its target. */
	static boolean guards(LivingEntity attacker, LivingEntity victim, String type, float amount) {
		CasterState state = SpellEngine.peek(victim);
		if (state != null && state.frozen > 0) {
			state.banked += amount;
			return true;
		}
		MythicEntity colossus = attacker == victim ? null : colossus(victim);
		if (colossus != null) {
			colossus.absorb(amount);
			return true;
		}
		return false;
	}

	/** Someone stuck in stopped time can't hurt anybody. */
	static boolean frozen(DamageSource source) {
		CasterState state = source.getDirectEntity() instanceof LivingEntity living ? SpellEngine.peek(living) : null;
		return state != null && state.frozen > 0;
	}
}
