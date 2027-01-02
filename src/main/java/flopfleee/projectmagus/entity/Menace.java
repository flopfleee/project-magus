package flopfleee.projectmagus.entity;

import java.util.Set;
import net.minecraft.world.entity.LivingEntity;

/** How hard everything hits, next to the numbers that are written down for each of its blows. All of it in one place, so that it can all be changed at once. */
public final class Menace {
	/** No one blow does more than this because of it. Those that did already still do. */
	private static final float MOST = 17;

	/** Things that go on hurting for as long as they have hold of somebody, and add up to plenty as it is. */
	private static final Set<String> HOLDING = Set.of("dukes_chain", "vayle_embrace", "gaze_of_the_deep", "swallowed", "first_pour");

	private Menace() {
	}

	public static float of(LivingEntity by) {
		// In decent kilnsteel, the big ones that everybody can see coming take not quite half of ten hearts, and most of the rest about a third.
		return switch (by) {
			case null -> 1;
			// The Kiln, where people arrive with nothing on.
			case KilnMob mob -> 1.3F;
			case CinderMage mage -> 1.3F;
			case FirstTryEntity first -> 1.2F;
			// The Gloaming, where they don't.
			case DuskMob mob -> 1.4F;
			case Hushed hushed -> 1.4F;
			case GloamBeast beast -> 1.4F;
			case KindVayleEntity vayle -> 1.3F;
			case VayleDreamEntity dream -> 1.3F;
			case WhaleEntity whale -> 1.3F;
			// The last two, which nobody gets to without having been through both of those.
			case StagedMob mob -> 1.45F;
			case RealmBoss<?> boss -> 1.3F;
			case ArchDukeEntity duke -> 1.2F;
			case MichaelEntity michael -> 1.3F;
			case NoctharothEntity god -> 1.2F;
			default -> 1;
		};
	}

	/** What one of its blows really comes to. */
	public static float blow(LivingEntity by, float amount, String type) {
		float more = HOLDING.contains(type) ? 1 : of(by);
		return more == 1 ? amount : Math.max(amount, Math.min(MOST, amount * more));
	}
}
