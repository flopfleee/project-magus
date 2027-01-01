package flopfleee.projectmagus.duel;

import flopfleee.projectmagus.magic.CasterState;
import flopfleee.projectmagus.magic.Grace;
import flopfleee.projectmagus.magic.School;
import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.magic.Spellbook;
import flopfleee.projectmagus.magic.Strikes;
import flopfleee.projectmagus.net.MagusNetworking;
import java.util.EnumSet;
import java.util.Set;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.phys.Vec3;

/** Somebody's own self, made of light, with everything they have in their slots and every vow they have sworn. It knows how they fight, because it has been watching. */
public final class Reflection implements DuelManager.Bout {
	public static final String TAG = "projectmagus.reflection";
	private final LivingEntity original;
	private final Mannequin body;
	private final MageMind mind;
	private boolean done;
	private boolean spared;
	private int kneeling;

	private Reflection(LivingEntity original, Mannequin body, Set<Spell> book, Vec3 centre, double ring) {
		this.original = original;
		this.body = body;
		CasterState state = SpellEngine.state(body);
		state.forcedTarget = original;
		state.onlyHarms = original;
		this.mind = new MageMind(body, original, book, Difficulty.MEDIUM, centre, ring);
	}

	/** @param health how much it has, as a share of theirs */
	public static Reflection of(LivingEntity original, ServerLevel level, Vec3 at, float yaw, float health, Vec3 centre, double ring) {
		Mannequin body = DuelManager.spawnMage(level, at, yaw, "storm_caller", original.getName().copy());
		body.addTag(TAG);
		if (original instanceof ServerPlayer player) {
			body.setComponent(DataComponents.PROFILE, ResolvableProfile.createResolved(player.getGameProfile()));
		} else if (original instanceof Mannequin mage) {
			body.setComponent(DataComponents.PROFILE, mage.getProfile());
		}
		for (EquipmentSlot slot : EquipmentSlot.values()) {
			if (slot != EquipmentSlot.BODY && slot != EquipmentSlot.SADDLE) {
				body.setItemSlot(slot, original.getItemBySlot(slot).copy());
			}
		}
		body.getAttribute(Attributes.MAX_HEALTH).setBaseValue(Math.max(10, original.getMaxHealth() * health));
		body.setHealth(body.getMaxHealth());
		Grace.set(body, Grace.of(original));
		if (School.of(original) != null) {
			School.set(body, School.of(original), School.robed(original));
		}
		Set<Spell> book = EnumSet.noneOf(Spell.class);
		if (original instanceof ServerPlayer player) {
			for (int i = 0; i < Spellbook.SLOTS; i++) {
				Spell spell = Spellbook.of(player).inSlot(i);
				// Nothing that needs an object it hasn't got.
				if (spell != null && !spell.needsRelic() && !spell.isUltimate() && !spell.isGiven()) {
					book.add(spell);
				}
			}
		}
		if (book.stream().noneMatch(spell -> spell.kind == flopfleee.projectmagus.magic.SpellKind.ASSAULT)) {
			book.add(Spell.EMBER_LASH); // it was always going to find something
		}
		Reflection reflection = new Reflection(original, body, book, centre, ring);
		DuelManager.add(reflection);
		return reflection;
	}

	public Mannequin body() {
		return body;
	}

	/** Whether they let it go. */
	public boolean spared() {
		return spared;
	}

	/** Whether there is anything left of it. */
	public boolean standing() {
		return !done && body.isAlive() && !body.isRemoved();
	}

	@Override
	public boolean tick() {
		if (!standing() || !original.isAlive() || original.level() != body.level()) {
			return false;
		}
		if (body.getHealth() < body.getMaxHealth() * 0.25F && Grace.has(original, flopfleee.projectmagus.magic.Vow.MERCY)) {
			// It knows that they won't, so it stays down and waits to be let go.
			if (++kneeling > Grace.KNEEL + 4) {
				spared = true;
				return false;
			}
			return true;
		}
		mind.tick();
		return true;
	}

	@Override
	public void finish() {
		if (!done) {
			done = true;
			if (!body.isRemoved()) {
				MagusNetworking.animate(body, "");
				body.discard();
			}
		}
	}

	@Override
	public boolean involves(LivingEntity entity) {
		return entity == body;
	}

	@Override
	public boolean watchedBy(ServerPlayer player) {
		return false;
	}

	@Override
	public void onCast(CasterState state) {
		if (state.caster == original) {
			mind.onFoeCast(state);
		}
	}

	@Override
	public void onStrike(CasterState state, Strikes.Kind kind) {
		if (state.caster == original) {
			mind.onFoeStrike(kind);
		}
	}
}
