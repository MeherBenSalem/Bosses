package com.nightbeam.remnants.worldgen;

import com.nightbeam.remnants.init.ModStructureProcessors;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Adds the surface stair ({@link CatacombsStairPlan}) to the Gravebound Catacombs' entry piece. It runs last on that
 * piece only, after the weathering processors, and sizes the shaft from the chunk generator's own terrain height so
 * every chunk the piece crosses builds the same stair.
 */
public final class CatacombsStairProcessor extends StructureProcessor {
	public static final CatacombsStairProcessor INSTANCE = new CatacombsStairProcessor();
	public static final MapCodec<CatacombsStairProcessor> CODEC = MapCodec.unit(() -> INSTANCE);

	private CatacombsStairProcessor() {
	}

	@Override
	protected StructureProcessorType<?> getType() {
		return ModStructureProcessors.CATACOMBS_SURFACE_STAIR.get();
	}

	@Override
	public List<StructureTemplate.StructureBlockInfo> finalizeProcessing(ServerLevelAccessor level, BlockPos offset, BlockPos pos,
			List<StructureTemplate.StructureBlockInfo> originalBlockInfos, List<StructureTemplate.StructureBlockInfo> processedBlockInfos,
			StructurePlaceSettings settings) {
		int top = CatacombsStairPlan.top(highestGround(level, offset, settings), level.getMaxBuildHeight() - 1 - offset.getY());
		BoundingBox box = settings.getBoundingBox();
		List<StructureTemplate.StructureBlockInfo> stair = new ArrayList<>();
		Set<BlockPos> taken = new HashSet<>();
		for (CatacombsStairPlan.Block b : CatacombsStairPlan.blocks(top)) {
			BlockPos at = world(settings, offset, b.x(), b.y(), b.z());
			if (box != null && !box.isInside(at)) continue;
			if (box != null && level.getBlockState(at).is(BlockTags.FEATURES_CANNOT_REPLACE)) continue;
			BlockState state = state(b, top);
			// Clear first, so a step or lantern set where ground water stood does not come out waterlogged.
			if (!state.isAir()) stair.add(new StructureTemplate.StructureBlockInfo(at, Blocks.AIR.defaultBlockState(), null));
			stair.add(new StructureTemplate.StructureBlockInfo(at, state, null));
			taken.add(at);
		}
		if (stair.isEmpty()) return processedBlockInfos;
		List<StructureTemplate.StructureBlockInfo> out = new ArrayList<>(processedBlockInfos.size() + stair.size());
		for (StructureTemplate.StructureBlockInfo info : processedBlockInfos) {
			if (!taken.contains(info.pos())) out.add(info);
		}
		out.addAll(stair);
		return out;
	}

	/** The highest terrain block over the shaft's columns, in template y, from the generator rather than the chunk. */
	private static int highestGround(ServerLevelAccessor level, BlockPos offset, StructurePlaceSettings settings) {
		ServerLevel server = level.getLevel();
		ChunkGenerator generator = server.getChunkSource().getGenerator();
		RandomState random = server.getChunkSource().randomState();
		int highest = Integer.MIN_VALUE;
		for (int x = CatacombsStairPlan.SAMPLE_MIN_X; x <= CatacombsStairPlan.SAMPLE_MAX_X; x++) {
			for (int z = CatacombsStairPlan.SAMPLE_MIN_Z; z <= CatacombsStairPlan.SAMPLE_MAX_Z; z++) {
				BlockPos column = world(settings, offset, x, 0, z);
				int height = generator.getBaseHeight(column.getX(), column.getZ(), Heightmap.Types.WORLD_SURFACE_WG, level, random);
				highest = Math.max(highest, height - 1 - offset.getY());
			}
		}
		return highest;
	}

	private static BlockPos world(StructurePlaceSettings settings, BlockPos offset, int x, int y, int z) {
		return StructureTemplate.calculateRelativePosition(settings, new BlockPos(x, y, z)).offset(offset);
	}

	/** States are in the template's frame; placement turns them with the piece. */
	private static BlockState state(CatacombsStairPlan.Block b, int top) {
		return switch (b.kind()) {
			case STEP -> Blocks.DEEPSLATE_TILE_STAIRS.defaultBlockState()
					.setValue(StairBlock.FACING, direction(b.facing()))
					.setValue(StairBlock.HALF, Half.BOTTOM);
			case PILLAR -> Blocks.POLISHED_DEEPSLATE.defaultBlockState();
			case WALL -> Blocks.DEEPSLATE_BRICKS.defaultBlockState();
			case RIM -> Blocks.DEEPSLATE_TILES.defaultBlockState();
			case POST -> Blocks.DEEPSLATE_TILE_WALL.defaultBlockState();
			case LANTERN -> Blocks.SOUL_LANTERN.defaultBlockState();
			case AIR -> Blocks.AIR.defaultBlockState();
		};
	}

	private static Direction direction(CatacombsStairPlan.Facing facing) {
		return switch (facing) {
			case NORTH -> Direction.NORTH;
			case SOUTH -> Direction.SOUTH;
			case WEST -> Direction.WEST;
			case EAST -> Direction.EAST;
			case NONE -> throw new IllegalArgumentException("a step needs a facing");
		};
	}
}
