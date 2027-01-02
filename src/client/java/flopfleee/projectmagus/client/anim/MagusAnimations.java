package flopfleee.projectmagus.client.anim;

import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranim.api.PlayerAnimationAccess;
import com.zigythebird.playeranim.api.PlayerAnimationFactory;
import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractFadeModifier;
import com.zigythebird.playeranimcore.api.firstPerson.FirstPersonConfiguration;
import com.zigythebird.playeranimcore.api.firstPerson.FirstPersonMode;
import com.zigythebird.playeranimcore.animation.layered.modifier.SpeedModifier;
import com.zigythebird.playeranimcore.easing.EasingType;
import com.zigythebird.playeranimcore.enums.PlayState;
import flopfleee.projectmagus.ProjectMagus;
import flopfleee.projectmagus.client.arena.Fight2D;
import flopfleee.projectmagus.magic.Spell;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.Entity;

/** Plays the animations in assets/projectmagus/player_animations on players and mannequins. */
public final class MagusAnimations {
	private static final Identifier LAYER = ProjectMagus.id("casting");

	/** Whoever is standing ready. It is for standing still in: the legs have to be let go of when they walk. */
	private static final Map<Avatar, Integer> READY = new WeakHashMap<>();

	private MagusAnimations() {
	}

	private static void tick() {
		READY.entrySet().removeIf(ready -> {
			Avatar avatar = ready.getKey();
			double x = avatar.getX() - avatar.xo, z = avatar.getZ() - avatar.zo;
			if (!avatar.isRemoved() && (x * x + z * z < 0.0004 && avatar.onGround() || avatar.tickCount - ready.getValue() < 8)) {
				return false; // the first few ticks are them being put in their places
			}
			if (PlayerAnimationAccess.getPlayerAnimationLayer(avatar, LAYER) instanceof PlayerAnimationController controller) {
				controller.stopTriggeredAnimation();
			}
			return true;
		});
	}

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(minecraft -> tick());
		// Above most emote mods, so a spell always wins over a wave.
		PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(LAYER, 1500, avatar -> {
			PlayerAnimationController controller = new PlayerAnimationController(avatar, (c, data, setter) -> PlayState.STOP);
			controller.addModifierLast(new SpeedModifier(1));
			controller.setFirstPersonMode(FirstPersonMode.THIRD_PERSON_MODEL);
			controller.setFirstPersonConfiguration(new FirstPersonConfiguration(true, true, true, true, true));
			return controller;
		});
	}

	public static void play(Entity entity, String name) {
		if (!(entity instanceof Avatar avatar) || !(PlayerAnimationAccess.getPlayerAnimationLayer(avatar, LAYER) instanceof PlayerAnimationController controller)) {
			return;
		}
		// Through your own eyes a hammer only needs to come down. The whole arm gets in the way of what it is hitting, and the same goes for bellows.
		controller.setFirstPersonMode(name.equals("hammer_fall") || name.equals("pump") ? FirstPersonMode.NONE : FirstPersonMode.THIRD_PERSON_MODEL);
		READY.remove(avatar);
		if (name.equals("stance")) {
			READY.put(avatar, avatar.tickCount);
		}
		if (name.isEmpty()) {
			controller.stopTriggeredAnimation();
			return;
		}
		// In a 2D match everyone's hands move a quarter faster. Falling over takes as long as it takes.
		boolean quick = Fight2D.isFighter(entity) && (name.startsWith("strike_") || Spell.byId(name) != null);
		for (var modifier : controller.getModifiers()) {
			if (modifier instanceof SpeedModifier speed) {
				speed.speed = quick ? 1.25F : 1;
			}
		}
		// A short blend from whatever they were doing keeps chained spells fluid.
		controller.replaceAnimationWithFade(AbstractFadeModifier.standardFadeIn(3, EasingType.EASE_OUT_QUAD), ProjectMagus.id(name), true);
	}
}
