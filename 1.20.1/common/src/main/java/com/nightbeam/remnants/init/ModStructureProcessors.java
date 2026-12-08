package com.nightbeam.remnants.init;

import com.nightbeam.remnants.registry.RegistryHolder;
import com.nightbeam.remnants.worldgen.CatacombsStairProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;

/** Structure processors the mod's worldgen data refers to by id. */
public final class ModStructureProcessors {
	/** The Gravebound Catacombs' surface stair, run on the entry piece only. */
	public static final RegistryHolder<StructureProcessorType<?>> CATACOMBS_SURFACE_STAIR = new RegistryHolder<>("catacombs_surface_stair");

	private ModStructureProcessors() {
	}

	public static StructureProcessorType<CatacombsStairProcessor> createCatacombsSurfaceStair() {
		return () -> CatacombsStairProcessor.CODEC;
	}
}
