package com.nightbeam.remnants.init;

import com.mojang.serialization.MapCodec;
import com.nightbeam.remnants.registry.RegistryHolder;
import com.nightbeam.remnants.worldgen.CatacombsStairProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;

/** Structure processors the mod's worldgen data refers to by id. Since 26.2 the registry holds their codecs. */
public final class ModStructureProcessors {
	/** The Gravebound Catacombs' surface stair, run on the entry piece only. */
	public static final RegistryHolder<MapCodec<? extends StructureProcessor>> CATACOMBS_SURFACE_STAIR = new RegistryHolder<>("catacombs_surface_stair");

	private ModStructureProcessors() {
	}

	public static MapCodec<CatacombsStairProcessor> createCatacombsSurfaceStair() {
		return CatacombsStairProcessor.CODEC;
	}
}
