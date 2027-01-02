package flopfleee.projectmagus.entity;

import flopfleee.projectmagus.MagusSounds;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** A deed of gift. There were three hundred and ten of them, and nobody ever thought to ask for a receipt. */
public class DeedEntity extends MagicEntity {
	public static final double REACH = 1.5;

	public DeedEntity(EntityType<? extends DeedEntity> type, Level level) {
		super(type, level);
	}

	/** @param who which of the Aeons signed it, counting from nought */
	public DeedEntity(ServerLevel level, CollectorEntity him, Vec3 at, int who) {
		this(MagusEntities.DEED, level);
		setup(him, null, at, 0);
		setStage(who);
	}

	@Override
	protected void serverTick(ServerLevel level) {
		if (!(getOwner() instanceof CollectorEntity him) || !him.isAlive() || him.act() != CollectorEntity.Act.CONTRACT) {
			discard();
			return;
		}
		for (ServerPlayer player : level.players()) {
			if (player.isAlive() && !player.isSpectator() && player.getBoundingBox().getCenter().distanceTo(position()) < REACH + 0.4 && him.carry(player, stage())) {
				MagusSounds.play(level, position(), MagusSounds.PAPER, 1.5F, 1.1F);
				discard();
				return;
			}
		}
	}
}
