package com.nightbeam.remnants.worldgen;

import java.util.ArrayList;
import java.util.List;

/**
 * The surface stair of the Gravebound Catacombs, in the entry stair template's own frame (x 0..14, y 0..35,
 * z 0..17). The entry mausoleum sits underground with no way in short of digging, which build protection forbids,
 * so a spiral stair climbs from the mausoleum floor (standing layer y 28) through its ceiling and roof to the
 * surface. It stays inside the template's footprint, so every chunk that places the piece places its share of the
 * stair, and it depends only on {@code top}, which every chunk computes the same way.
 *
 * <p>Plain Java on purpose: the regression checks it without Minecraft.
 */
public final class CatacombsStairPlan {
	public enum Kind { STEP, PILLAR, WALL, RIM, POST, LANTERN, AIR }

	public enum Facing { NORTH, SOUTH, WEST, EAST, NONE }

	public record Block(int x, int y, int z, Kind kind, Facing facing) {
	}

	/** First air layer of the mausoleum (its floor course is y 27). */
	public static final int ROOM_FLOOR = 28;
	/** Highest layer of the template (the mausoleum roof). */
	public static final int TEMPLATE_TOP = 35;
	/** First layer above the template, where the shaft walls start. */
	public static final int SHAFT_START = TEMPLATE_TOP + 1;
	public static final int PILLAR_X = 9;
	public static final int PILLAR_Z = 4;
	/** The cells around the pillar, in climbing order; step i stands in RING[i % 8] at y ROOM_FLOOR + i. */
	public static final int[][] RING = {{10, 5}, {10, 4}, {10, 3}, {9, 3}, {8, 3}, {8, 4}, {8, 5}, {9, 5}};
	/** The mausoleum floor cell a player steps from onto the first step. */
	public static final int APPROACH_X = 10;
	public static final int APPROACH_Z = 6;
	/** The balustrade post at the well that the first loop passes over and must keep. */
	public static final int[] BALUSTRADE = {8, ROOM_FLOOR, 5};
	public static final int WALL_MIN_X = 7;
	public static final int WALL_MAX_X = 11;
	public static final int WALL_MIN_Z = 2;
	public static final int WALL_MAX_Z = 6;
	/** Columns whose ground the shaft must reach: the wall ring plus one block, so no neighbour buries the exit. */
	public static final int SAMPLE_MIN_X = WALL_MIN_X - 1;
	public static final int SAMPLE_MAX_X = WALL_MAX_X + 1;
	public static final int SAMPLE_MIN_Z = WALL_MIN_Z - 1;
	public static final int SAMPLE_MAX_Z = WALL_MAX_Z + 1;
	/** Layers needed above {@code top}: the exit's headroom and the corner lanterns. */
	public static final int ABOVE_TOP = 3;

	private CatacombsStairPlan() {
	}

	/**
	 * The layer of the shaft's rim: the highest ground block over the sampled columns, never below the template's
	 * roof, and low enough that the exit and its lanterns fit under the build limit.
	 *
	 * @param highestGround highest non-air block over the sampled columns, in template y
	 * @param highestLayer  highest buildable layer, in template y
	 */
	public static int top(int highestGround, int highestLayer) {
		int top = Math.max(TEMPLATE_TOP, highestGround);
		return Math.max(TEMPLATE_TOP, Math.min(top, highestLayer - ABOVE_TOP));
	}

	public static Facing facing(int step) {
		if (step == 0) return direction(APPROACH_X, APPROACH_Z, RING[0][0], RING[0][1]);
		int[] from = RING[(step - 1) % RING.length];
		int[] to = RING[step % RING.length];
		return direction(from[0], from[1], to[0], to[1]);
	}

	private static Facing direction(int fx, int fz, int tx, int tz) {
		if (tx > fx) return Facing.EAST;
		if (tx < fx) return Facing.WEST;
		if (tz > fz) return Facing.SOUTH;
		if (tz < fz) return Facing.NORTH;
		throw new IllegalArgumentException("no movement");
	}

	public static int steps(int top) {
		return top - ROOM_FLOOR + 1;
	}

	public static boolean isWallCell(int x, int z) {
		boolean inside = x >= WALL_MIN_X && x <= WALL_MAX_X && z >= WALL_MIN_Z && z <= WALL_MAX_Z;
		boolean border = x == WALL_MIN_X || x == WALL_MAX_X || z == WALL_MIN_Z || z == WALL_MAX_Z;
		return inside && border;
	}

	public static boolean isCorner(int x, int z) {
		return (x == WALL_MIN_X || x == WALL_MAX_X) && (z == WALL_MIN_Z || z == WALL_MAX_Z);
	}

	/** Every block the stair sets, in placement order; later entries for the same position win. */
	public static List<Block> blocks(int top) {
		List<Block> out = new ArrayList<>();
		int steps = steps(top);
		// Clear the ring (cobwebs in the room, roof and ground above it), except the balustrade post.
		for (int[] cell : RING) {
			for (int y = ROOM_FLOOR; y <= top + ABOVE_TOP; y++) {
				if (cell[0] == BALUSTRADE[0] && y == BALUSTRADE[1] && cell[1] == BALUSTRADE[2]) continue;
				if (isStep(cell[0], y, cell[1], steps)) continue;
				out.add(new Block(cell[0], y, cell[1], Kind.AIR, Facing.NONE));
			}
		}
		out.add(new Block(APPROACH_X, ROOM_FLOOR, APPROACH_Z, Kind.AIR, Facing.NONE));
		out.add(new Block(APPROACH_X, ROOM_FLOOR + 1, APPROACH_Z, Kind.AIR, Facing.NONE));
		for (int i = 0; i < steps; i++) {
			int[] cell = RING[i % RING.length];
			out.add(new Block(cell[0], ROOM_FLOOR + i, cell[1], Kind.STEP, facing(i)));
		}
		for (int y = ROOM_FLOOR; y <= top; y++) out.add(new Block(PILLAR_X, y, PILLAR_Z, Kind.PILLAR, Facing.NONE));
		out.add(new Block(PILLAR_X, top + 1, PILLAR_Z, Kind.LANTERN, Facing.NONE));
		for (int y = top + 2; y <= top + ABOVE_TOP; y++) out.add(new Block(PILLAR_X, y, PILLAR_Z, Kind.AIR, Facing.NONE));
		for (int x = WALL_MIN_X; x <= WALL_MAX_X; x++) {
			for (int z = WALL_MIN_Z; z <= WALL_MAX_Z; z++) {
				if (!isWallCell(x, z)) continue;
				for (int y = SHAFT_START; y <= top; y++) out.add(new Block(x, y, z, y == top ? Kind.RIM : Kind.WALL, Facing.NONE));
				if (isCorner(x, z)) {
					out.add(new Block(x, top + 1, z, Kind.POST, Facing.NONE));
					out.add(new Block(x, top + 2, z, Kind.LANTERN, Facing.NONE));
				}
			}
		}
		return out;
	}

	private static boolean isStep(int x, int y, int z, int steps) {
		int i = y - ROOM_FLOOR;
		if (i < 0 || i >= steps) return false;
		int[] cell = RING[i % RING.length];
		return cell[0] == x && cell[1] == z;
	}
}
