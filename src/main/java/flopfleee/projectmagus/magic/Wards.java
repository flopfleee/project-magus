package flopfleee.projectmagus.magic;

import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.entity.AegisEntity;
import flopfleee.projectmagus.entity.SkullWallEntity;
import flopfleee.projectmagus.net.FxKind;
import flopfleee.projectmagus.net.MagusNetworking;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The questions an attack asks before it lands: is a wall in the way, is it being parried, is there a shield overhead? */
public final class Wards {
	private Wards() {
	}

	/** The enemy skull wall crossed by a straight path, or null. Your own wall never stops your own magic. */
	public static SkullWallEntity wallBetween(ServerLevel level, Vec3 from, Vec3 to, LivingEntity attacker) {
		for (SkullWallEntity wall : level.getEntitiesOfClass(SkullWallEntity.class, new AABB(from, to).inflate(SkullWallEntity.HALF_WIDTH + 1))) {
			if (wall.isSolid() && wall.getOwner() != attacker && wall.crosses(from, to)) {
				return wall;
			}
		}
		return null;
	}

	/** Whether the victim is inside their parry window and facing where the attack comes from. */
	public static boolean isParrying(LivingEntity victim, Vec3 origin) {
		CasterState state = SpellEngine.peek(victim);
		if (state == null || state.casting != Spell.MIRROR_WARD || state.castTick > Spell.MIRROR_WARD.active - Damnation.parryLoss(victim)) {
			return false;
		}
		Vec3 to = origin.subtract(victim.getEyePosition());
		Vec3 flat = new Vec3(to.x, 0, to.z);
		if (flat.lengthSqr() < 1.0E-4) {
			return false;
		}
		Vec3 look = Vec3.directionFromRotation(0, victim.getYRot());
		return flat.normalize().dot(look) > 0.25;
	}

	/** Rewards a parry: the ward's cost comes back and its recovery is skipped. */
	public static void parried(LivingEntity victim, Vec3 at) {
		ServerLevel level = (ServerLevel) victim.level();
		CasterState state = SpellEngine.state(victim);
		flopfleee.projectmagus.gear.Knacks.blocked(victim);
		if (!state.landed) {
			state.landed = true;
			state.mana = Math.min(state.maxMana, state.mana + Spell.MIRROR_WARD.mana + 10);
			state.cooldowns[Spell.MIRROR_WARD.ordinal()] = 10;
			state.dirty = true;
			if (Mastery.has(victim, MagusTree.RIPOSTE)) {
				state.empowered = true;
			}
			Mastery.earn(victim, 5);
			School.charge(victim, 6);
			ObjectSpells.streetwise(state);
			MagusNetworking.animate(victim, "parry");
		}
		MagusSounds.play(level, at, MagusSounds.MIRROR_PARRY, 1.2F, 0.95F + level.getRandom().nextFloat() * 0.1F);
		MagusNetworking.effect(level, FxKind.PARRY, victim, at, victim.getLookAngle(), 1);
	}

	/** The raised Aegis that covers a point from above, or null. */
	public static AegisEntity aegisAbove(ServerLevel level, Vec3 point) {
		for (AegisEntity aegis : level.getEntitiesOfClass(AegisEntity.class, new AABB(point, point).inflate(5))) {
			if (aegis.isUp() && aegis.covers(point)) {
				return aegis;
			}
		}
		return null;
	}
}
