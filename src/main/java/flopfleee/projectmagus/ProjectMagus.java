package flopfleee.projectmagus;

import flopfleee.projectmagus.duel.DuelManager;
import flopfleee.projectmagus.duel.MagusCommand;
import flopfleee.projectmagus.entity.MagusEntities;
import flopfleee.projectmagus.item.MagusItems;
import flopfleee.projectmagus.magic.Mastery;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.magic.Spellbook;
import flopfleee.projectmagus.net.MagusNetworking;
import flopfleee.projectmagus.ritual.MagusBlocks;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ProjectMagus implements ModInitializer {
	public static final String MOD_ID = "projectmagus";
	public static final Logger LOGGER = LoggerFactory.getLogger("Project Magus");

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}

	@Override
	public void onInitialize() {
		MagusConfig.load();
		MagusSounds.init();
		MagusParticles.init();
		MagusEntities.init();
		Spellbook.init();
		flopfleee.projectmagus.magic.Variations.init();
		Mastery.init();
		flopfleee.projectmagus.magic.School.init();
		flopfleee.projectmagus.magic.Damnation.init();
		flopfleee.projectmagus.magic.Grace.init();
		MagusBlocks.init();
		MagusItems.init();
		MagusNetworking.init();
		SpellEngine.init();
		DuelManager.init();
		flopfleee.projectmagus.duel.Ladder.init();
		flopfleee.projectmagus.heaven.Heaven.init(); // before hell, which closes up after both
		flopfleee.projectmagus.stair.Stair.init();
		flopfleee.projectmagus.hell.Hell.init();
		flopfleee.projectmagus.entity.Mending.init();
		flopfleee.projectmagus.item.Meal.init();
		flopfleee.projectmagus.gear.Gear.init();
		flopfleee.projectmagus.lore.Pages.init();
		flopfleee.projectmagus.kiln.Kiln.init();
		flopfleee.projectmagus.gloam.Gloam.init();
		flopfleee.projectmagus.realm.Seals.init();
		flopfleee.projectmagus.item.ArmItem.init();
		flopfleee.projectmagus.crossing.Crossing.init();
		flopfleee.projectmagus.hour.Hour.init();
		flopfleee.projectmagus.hour.HourglassItem.init();
		MagusCommand.init();
	}
}
