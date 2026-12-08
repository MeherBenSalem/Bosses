package com.nightbeam.remnants;

import com.nightbeam.remnants.worldgen.CatacombsStairPlan;
import com.nightbeam.remnants.worldgen.CatacombsStairPlan.Block;
import com.nightbeam.remnants.worldgen.CatacombsStairPlan.Kind;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import java.util.zip.GZIPInputStream;

/**
 * Discord and CurseForge reports: nobody could get into the Gravebound Catacombs on a default world, because the
 * entry mausoleum was buried with no way in, and build protection stops players digging. The entry piece now
 * carries a spiral stair to the surface. This walks that stair over the shipped entry template for flat ground,
 * hills and mountains, and checks that the data and both loaders wire the processor in.
 *
 * <p>Args: the common main sources, the common main resources, then each loader's main sources.
 */
public final class CatacombsStairRegression {
	private static final List<String> FAILURES = new ArrayList<>();
	private static final String PROCESSOR = "remnant_bosses:catacombs_surface_stair";
	/** Template blocks the stair must leave alone: lights, skulls, the well grate and its chain. */
	private static final List<String> KEEP = List.of("candle", "skull", "lantern", "chain", "iron_bars", "chest",
			"spawner", "jigsaw", "rooted_dirt", "hanging_roots");

	private CatacombsStairRegression() {
	}

	public static void main(String[] args) throws Exception {
		if (args.length < 4) throw new IllegalArgumentException("expected common sources, common resources and both loaders' sources");
		Path resources = Path.of(args[1]);
		Template template = Template.load(find(resources, "gravebound_catacombs/entry_stair.nbt"));

		check(CatacombsStairPlan.top(10, 300) == CatacombsStairPlan.TEMPLATE_TOP, "a stair never ends inside the roof");
		check(CatacombsStairPlan.top(80, 300) == 80, "the rim sits on the highest ground");
		check(CatacombsStairPlan.top(400, 300) == 297, "the exit fits under the build limit");
		for (int top : new int[] {35, 36, 37, 43, 64, 101, 250}) walk(template, top);

		// Data: only the entry pool runs the stair, through its own list that keeps the weathering.
		Path pools = find(resources, "worldgen/template_pool/gravebound_catacombs/entry.json").getParent();
		String entry = Files.readString(pools.resolve("entry.json"));
		check(entry.contains("\"remnant_bosses:gravebound_catacombs_entry\""), "entry pool uses the entry processor list");
		try (Stream<Path> files = Files.list(pools)) {
			for (Path pool : files.filter(p -> !p.getFileName().toString().equals("entry.json")).toList()) {
				check(!Files.readString(pool).contains("gravebound_catacombs_entry"), pool.getFileName() + " stays off the stair list");
			}
		}
		Path lists = find(resources, "worldgen/processor_list/gravebound_catacombs_weathering.json").getParent();
		String stairList = Files.readString(lists.resolve("gravebound_catacombs_entry.json"));
		String weathering = Files.readString(lists.resolve("gravebound_catacombs_weathering.json"));
		check(stairList.contains("\"" + PROCESSOR + "\""), "entry list runs the stair processor");
		check(stairList.lastIndexOf(PROCESSOR) > stairList.lastIndexOf("minecraft:protected_blocks"), "the stair runs last");
		for (String rule : List.of("cracked_deepslate_bricks", "cracked_deepslate_tiles", "cracked_polished_blackstone_bricks",
				"minecraft:cobweb", "minecraft:protected_blocks")) {
			check(weathering.contains(rule) && stairList.contains(rule), "entry list keeps " + rule);
		}

		Path common = Path.of(args[0]);
		requireIn(common, "worldgen/CatacombsStairProcessor.java", "CatacombsStairPlan.blocks(");
		requireIn(common, "init/ModStructureProcessors.java", "\"catacombs_surface_stair\"");
		for (int i = 2; i < args.length; i++) {
			if (!anySourceContains(Path.of(args[i]), "ModStructureProcessors.CATACOMBS_SURFACE_STAIR")) {
				FAILURES.add("stair processor not registered under " + args[i]);
			}
		}

		if (!FAILURES.isEmpty()) throw new IllegalStateException("Catacombs stair regression failed: " + FAILURES);
		System.out.println("Catacombs stair regression passed");
	}

	/** Lays the stair over the template with ground up to {@code top} above it, then climbs it. */
	private static void walk(Template template, int top) {
		String at = " (top " + top + ")";
		Map<Long, String> world = new HashMap<>(template.blocks);
		List<Block> plan = CatacombsStairPlan.blocks(top);
		for (Block b : plan) {
			if (b.x() < 0 || b.z() < 0 || b.x() >= template.sx || b.z() >= template.sz || b.y() < CatacombsStairPlan.ROOM_FLOOR) {
				FAILURES.add("stair leaves the entry footprint at " + b + at);
			}
			String before = template.blocks.get(key(b.x(), b.y(), b.z()));
			if (before != null && b.kind() != Kind.STEP && KEEP.stream().anyMatch(before::contains)) {
				FAILURES.add("stair replaces " + before + " at " + b + at);
			}
			if (before != null && (b.kind() == Kind.STEP || b.kind() == Kind.PILLAR) && b.y() <= 32 && !passable(before)) {
				FAILURES.add("room step or pillar lands on " + before + " at " + b + at);
			}
			if (before != null && b.kind() == Kind.STEP && KEEP.stream().anyMatch(before::contains)) {
				FAILURES.add("step replaces " + before + " at " + b + at);
			}
		}
		// Worst case: solid ground everywhere above the template up to the rim.
		for (int x = 0; x < template.sx; x++) {
			for (int z = 0; z < template.sz; z++) {
				for (int y = template.sy; y <= top; y++) world.put(key(x, y, z), "stone");
			}
		}
		for (Block b : plan) world.put(key(b.x(), b.y(), b.z()), b.kind().name());

		int floor = CatacombsStairPlan.ROOM_FLOOR;
		check(!passable(world.get(key(CatacombsStairPlan.APPROACH_X, floor - 1, CatacombsStairPlan.APPROACH_Z))), "approach has a floor" + at);
		check(air(world, CatacombsStairPlan.APPROACH_X, floor, CatacombsStairPlan.APPROACH_Z)
				&& air(world, CatacombsStairPlan.APPROACH_X, floor + 1, CatacombsStairPlan.APPROACH_Z), "approach is open" + at);
		List<Block> steps = plan.stream().filter(b -> b.kind() == Kind.STEP).toList();
		check(steps.size() == top - floor + 1, "one step per layer" + at);
		int px = CatacombsStairPlan.APPROACH_X, py = floor - 1, pz = CatacombsStairPlan.APPROACH_Z;
		for (Block s : steps) {
			check(Math.abs(s.x() - px) + Math.abs(s.z() - pz) == 1 && s.y() == py + 1, "step " + s + " follows on" + at);
			check(s.facing() == facingOf(s.x() - px, s.z() - pz), "step " + s + " faces the climb" + at);
			check(air(world, s.x(), s.y() + 1, s.z()) && air(world, s.x(), s.y() + 2, s.z()), "headroom over " + s + at);
			check("STEP".equals(world.get(key(s.x(), s.y(), s.z()))), "step " + s + " survives" + at);
			px = s.x();
			py = s.y();
			pz = s.z();
		}
		check(py == top, "the last step meets the rim" + at);
		boolean exit = false;
		for (int[] d : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
			int nx = px + d[0], nz = pz + d[1];
			if (CatacombsStairPlan.isWallCell(nx, nz) && !CatacombsStairPlan.isCorner(nx, nz)
					&& !passable(world.get(key(nx, top, nz))) && air(world, nx, top + 1, nz) && air(world, nx, top + 2, nz)) exit = true;
		}
		check(exit, "the last step opens onto the rim" + at);
		// Above the room nothing but the mausoleum's own well may open into the shaft, so ground water stays out.
		for (Block b : plan) {
			boolean inside = Math.abs(b.x() - CatacombsStairPlan.PILLAR_X) <= 1 && Math.abs(b.z() - CatacombsStairPlan.PILLAR_Z) <= 1;
			if (!inside || b.y() < 34 || b.y() > top) continue;
			for (int[] d : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
				int nx = b.x() + d[0], nz = b.z() + d[1];
				boolean neighbourInside = Math.abs(nx - CatacombsStairPlan.PILLAR_X) <= 1 && Math.abs(nz - CatacombsStairPlan.PILLAR_Z) <= 1;
				if (!neighbourInside && passable(world.get(key(nx, b.y(), nz)))) {
					FAILURES.add("shaft open to the ground at " + nx + "," + b.y() + "," + nz + at);
				}
			}
		}
	}

	private static CatacombsStairPlan.Facing facingOf(int dx, int dz) {
		if (dx > 0) return CatacombsStairPlan.Facing.EAST;
		if (dx < 0) return CatacombsStairPlan.Facing.WEST;
		if (dz > 0) return CatacombsStairPlan.Facing.SOUTH;
		return CatacombsStairPlan.Facing.NORTH;
	}

	private static boolean air(Map<Long, String> world, int x, int y, int z) {
		String s = world.get(key(x, y, z));
		return s == null || s.equals("AIR") || s.equals("minecraft:air") || s.equals("minecraft:cave_air");
	}

	private static boolean passable(String s) {
		return s == null || s.equals("AIR") || s.equals("minecraft:air") || s.equals("minecraft:cave_air");
	}

	private static long key(int x, int y, int z) {
		return ((long) x << 40) | ((long) (y & 0xFFFFF) << 20) | (z & 0xFFFFF);
	}

	private static void check(boolean ok, String name) {
		if (!ok) FAILURES.add(name);
	}

	private static Path find(Path root, String suffix) throws IOException {
		try (Stream<Path> files = Files.walk(root)) {
			return files.filter(p -> p.toString().replace('\\', '/').endsWith("/" + suffix)).findFirst()
					.orElseThrow(() -> new IllegalStateException("missing " + suffix + " under " + root));
		}
	}

	private static void requireIn(Path root, String relative, String needle) throws Exception {
		Path file;
		try (Stream<Path> files = Files.walk(root)) {
			file = files.filter(p -> p.toString().replace('\\', '/').endsWith("/remnants/" + relative)).findFirst().orElse(null);
		}
		if (file == null) {
			FAILURES.add("missing " + relative);
			return;
		}
		if (!Files.readString(file).contains(needle)) FAILURES.add(relative + " lacks " + needle);
	}

	private static boolean anySourceContains(Path root, String needle) throws Exception {
		if (!Files.isDirectory(root)) return false;
		try (Stream<Path> files = Files.walk(root)) {
			for (Path file : files.filter(p -> p.toString().endsWith(".java")).toList()) {
				if (Files.readString(file).contains(needle)) return true;
			}
		}
		return false;
	}

	/** Just enough of a structure template: its size and the block name at each stored position. */
	private record Template(int sx, int sy, int sz, Map<Long, String> blocks) {
		@SuppressWarnings("unchecked")
		static Template load(Path file) throws IOException {
			Map<String, Object> root;
			try (InputStream in = new GZIPInputStream(Files.newInputStream(file)); DataInputStream data = new DataInputStream(in)) {
				int type = data.readUnsignedByte();
				data.readUTF();
				root = (Map<String, Object>) read(data, type);
			}
			List<Object> size = (List<Object>) root.get("size");
			List<Object> palette = (List<Object>) root.get("palette");
			Map<Long, String> blocks = new HashMap<>();
			for (Object o : (List<Object>) root.get("blocks")) {
				Map<String, Object> b = (Map<String, Object>) o;
				List<Object> pos = (List<Object>) b.get("pos");
				Map<String, Object> state = (Map<String, Object>) palette.get((Integer) b.get("state"));
				blocks.put(key((Integer) pos.get(0), (Integer) pos.get(1), (Integer) pos.get(2)), (String) state.get("Name"));
			}
			return new Template((Integer) size.get(0), (Integer) size.get(1), (Integer) size.get(2), blocks);
		}

		private static Object read(DataInputStream in, int type) throws IOException {
			switch (type) {
				case 1: return in.readByte();
				case 2: return in.readShort();
				case 3: return in.readInt();
				case 4: return in.readLong();
				case 5: return in.readFloat();
				case 6: return in.readDouble();
				case 7: { byte[] b = new byte[in.readInt()]; in.readFully(b); return b; }
				case 8: { byte[] b = new byte[in.readUnsignedShort()]; in.readFully(b); return new String(b, StandardCharsets.UTF_8); }
				case 9: {
					int element = in.readUnsignedByte();
					int n = in.readInt();
					List<Object> list = new ArrayList<>(n);
					for (int i = 0; i < n; i++) list.add(read(in, element));
					return list;
				}
				case 10: {
					Map<String, Object> map = new LinkedHashMap<>();
					for (int t = in.readUnsignedByte(); t != 0; t = in.readUnsignedByte()) map.put(in.readUTF(), read(in, t));
					return map;
				}
				case 11: { int n = in.readInt(); int[] a = new int[n]; for (int i = 0; i < n; i++) a[i] = in.readInt(); return a; }
				case 12: { int n = in.readInt(); long[] a = new long[n]; for (int i = 0; i < n; i++) a[i] = in.readLong(); return a; }
				default: throw new IOException("bad NBT tag " + type);
			}
		}
	}
}
