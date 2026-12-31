package flopfleee.projectmagus.duel;

import flopfleee.projectmagus.entity.NoctharothEntity;
import flopfleee.projectmagus.magic.CasterState;
import flopfleee.projectmagus.magic.SpellActions;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.net.MagusNetworking;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.phys.Vec3;

/** Three computer-controlled mages against the god of darkness, with nothing scripted, for someone to watch. */
public class GodBout implements DuelManager.Bout {
	private static final float HEALTH = 60;
	private static final int TIME_LIMIT = 20 * 300;

	private final ServerLevel level;
	private final ServerPlayer viewer;
	private final NoctharothEntity god;
	private final List<MageMind> mages = new ArrayList<>();
	private int time;
	private int endIn = -1;

	private GodBout(ServerLevel level, ServerPlayer viewer, NoctharothEntity god) {
		this.level = level;
		this.viewer = viewer;
		this.god = god;
	}

	/** How tough it is, how hard it hits and how quickly it follows one thing with another. */
	public static NoctharothEntity summon(ServerLevel level, Vec3 at, float yaw, Difficulty difficulty) {
		return switch (difficulty) {
			case EASY -> NoctharothEntity.summon(level, at, yaw, 300, 0.55F, 1.7F);
			case MEDIUM -> NoctharothEntity.summon(level, at, yaw, 500, 0.8F, 1);
			case HARD -> NoctharothEntity.summon(level, at, yaw, 800, 1.1F, 0.6F);
		};
	}

	public static GodBout begin(ServerPlayer viewer) {
		ServerLevel level = viewer.level();
		DuelManager.stopWatchedBy(viewer);
		Vec3 forward = Vec3.directionFromRotation(0, viewer.getYRot());
		Vec3 side = forward.cross(new Vec3(0, 1, 0));
		Vec3 centre = SpellActions.ground(level, viewer.position().add(forward.scale(20)), 8);
		NoctharothEntity god = summon(level, centre.add(forward.scale(6)), viewer.getYRot() + 180, Difficulty.MEDIUM);
		god.temper(1000, 0.8F, 0.8F); // there are three of them
		GodBout bout = new GodBout(level, viewer, god);
		Random random = new Random(level.getRandom().nextLong());
		List<String> names = new ArrayList<>(ExhibitionBout.NAMES);
		List<String> skins = new ArrayList<>(ExhibitionBout.SKINS);
		Collections.shuffle(names, random);
		Collections.shuffle(skins, random);
		for (int i = 0; i < 3; i++) {
			Vec3 at = SpellActions.ground(level, centre.add(side.scale((i - 1) * 6)).add(forward.scale(i == 1 ? -8 : -6)), 8);
			Mannequin mage = DuelManager.spawnMage(level, at, viewer.getYRot(), skins.get(i), Component.literal(names.get(i)));
			mage.getAttribute(Attributes.MAX_HEALTH).setBaseValue(HEALTH);
			mage.setHealth(HEALTH);
			MageMind mind = new MageMind(mage, god, ExhibitionBout.randomBook(random), Difficulty.HARD, null, 0);
			SpellEngine.state(mage).manaRegen = 3;
			bout.mages.add(mind);
			MagusNetworking.animate(mage, "stance");
		}
		viewer.sendSystemMessage(Component.translatable("commands.projectmagus.god.watch", names.get(0), names.get(1), names.get(2)));
		DuelManager.add(bout);
		return bout;
	}

	public NoctharothEntity god() {
		return god;
	}

	public List<LivingEntity> standing() {
		return mages.stream().map(mind -> (LivingEntity) mind.self).filter(LivingEntity::isAlive).toList();
	}

	@Override
	public boolean tick() {
		if (viewer.isRemoved() || viewer.level() != level) {
			return false;
		}
		time++;
		if (endIn >= 0) {
			return endIn-- > 0;
		}
		if (!god.isAlive() || god.isRemoved()) {
			endIn = NoctharothEntity.DYING + 60;
			standing().forEach(mage -> MagusNetworking.animate(mage, "victory"));
			viewer.sendSystemMessage(Component.translatable("commands.projectmagus.god.won"));
			return true;
		}
		if (standing().isEmpty() || time > TIME_LIMIT) {
			endIn = 60;
			viewer.sendSystemMessage(Component.translatable("commands.projectmagus.god.lost", (int) Math.ceil(100 * god.getHealth() / god.getMaxHealth())));
			return true;
		}
		if (god.act() == NoctharothEntity.Act.ARRIVE) {
			return true;
		}
		for (MageMind mind : mages) {
			if (mind.self.isAlive()) {
				mind.haven = god.lights().stream().min(java.util.Comparator.comparingDouble(light -> light.distanceToSqr(mind.self.position()))).orElse(null);
				mind.tick();
			}
		}
		return true;
	}

	@Override
	public void onCast(CasterState state) {
		if (state.caster == god) {
			mages.stream().filter(mind -> mind.self.isAlive()).forEach(mind -> mind.onFoeCast(state));
		}
	}

	@Override
	public void finish() {
		for (MageMind mind : mages) {
			if (!mind.self.isRemoved()) {
				mind.self.discard();
			}
		}
		if (!god.isRemoved() && god.isAlive()) {
			god.banish();
		}
	}

	@Override
	public boolean involves(LivingEntity entity) {
		return entity == god || mages.stream().anyMatch(mind -> mind.self == entity);
	}

	@Override
	public boolean watchedBy(ServerPlayer player) {
		return player == viewer;
	}
}
