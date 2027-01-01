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
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.Entity;

/** Plays the animations in assets/projectmagus/player_animations on players and mannequins. */
public final class MagusAnimations {
	private static final Identifier LAYER = ProjectMagus.id("casting");

	private MagusAnimations() {
	}

	public static void init() {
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
