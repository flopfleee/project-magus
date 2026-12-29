package flopfleee.projectmagus.client.anim;

import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranim.api.PlayerAnimationAccess;
import com.zigythebird.playeranim.api.PlayerAnimationFactory;
import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractFadeModifier;
import com.zigythebird.playeranimcore.api.firstPerson.FirstPersonConfiguration;
import com.zigythebird.playeranimcore.api.firstPerson.FirstPersonMode;
import com.zigythebird.playeranimcore.easing.EasingType;
import com.zigythebird.playeranimcore.enums.PlayState;
import flopfleee.projectmagus.ProjectMagus;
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
			controller.setFirstPersonMode(FirstPersonMode.THIRD_PERSON_MODEL);
			controller.setFirstPersonConfiguration(new FirstPersonConfiguration(true, true, true, true, true));
			return controller;
		});
	}

	public static void play(Entity entity, String name) {
		if (!(entity instanceof Avatar avatar) || !(PlayerAnimationAccess.getPlayerAnimationLayer(avatar, LAYER) instanceof PlayerAnimationController controller)) {
			return;
		}
		if (name.isEmpty()) {
			controller.stopTriggeredAnimation();
			return;
		}
		// A short blend from whatever they were doing keeps chained spells fluid.
		controller.replaceAnimationWithFade(AbstractFadeModifier.standardFadeIn(3, EasingType.EASE_OUT_QUAD), ProjectMagus.id(name), true);
	}
}
