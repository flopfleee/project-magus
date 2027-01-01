package flopfleee.projectmagus.entity;

import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.net.FxKind;
import flopfleee.projectmagus.net.MagusNetworking;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Another one of her. It does everything that she does, apart from being there. It hasn't got a shadow, and it can't stand the light. */
public class VayleDreamEntity extends Monster {
	private KindVayleEntity her;
	private int which;
	private int age;

	public VayleDreamEntity(EntityType<? extends VayleDreamEntity> type, Level level) {
		super(type, level);
		noPhysics = true;
		setNoGravity(true);
		xpReward = 0;
	}

	void copy(KindVayleEntity her, int which) {
		this.her = her;
		this.which = which;
	}

	@Override
	protected void registerGoals() {
	}

	@Override
	public void travel(Vec3 input) {
	}

	@Override
	public void checkDespawn() {
	}

	@Override
	public void tick() {
		super.tick();
		if (!(level() instanceof ServerLevel level) || !isAlive()) {
			return;
		}
		if (her == null || !her.isAlive() || ++age > 20 * 20 || her.lit(position())) {
			pop(level);
			return;
		}
		// Opposite her, or a third of the way round, whichever it is supposed to be.
		Vec3 middle = her.prey() == null ? her.position() : her.prey().position();
		Vec3 out = her.position().subtract(middle).multiply(1, 0, 1).yRot((which + 1) * Mth.TWO_PI / 3);
		Vec3 to = middle.add(out).multiply(1, 0, 1).add(0, her.getY(), 0);
		Vec3 step = to.subtract(position());
		setPos(position().add(step.length() > 0.8 ? step.normalize().scale(0.8) : step));
		needsSync = true;
		Vec3 look = middle.subtract(position());
		setYRot((float) (Mth.atan2(look.z, look.x) * Mth.RAD_TO_DEG) - 90);
		setYBodyRot(getYRot());
		setYHeadRot(getYRot());
	}

	void pop(ServerLevel level) {
		MagusNetworking.effect(level, FxKind.GLOAM, null, position().add(0, 1.4, 0), Vec3.ZERO, 46);
		MagusSounds.play(level, position(), MagusSounds.DREAM_POP, 1.5F, 1);
		discard();
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (source.getEntity() instanceof LivingEntity by && by != this) {
				if (her != null && by instanceof ServerPlayer player) {
				her.drowse(player, 22); // that is what comes of hitting a dream
			}
			pop(level);
		}
		return false;
	}
}
