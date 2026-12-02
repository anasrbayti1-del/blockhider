package dev.blockhider.storage;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;

import net.fabricmc.loader.api.FabricLoader;

import dev.blockhider.BlockHiderClient;
import dev.blockhider.api.BlockHiderApi;

/**
 * Verwaltet alle versteckten Bloecke.
 *
 * <ul>
 *   <li>Pro Singleplayer-Welt bzw. Server eine JSON-Datei in {@code config/blockhider/worlds/}.</li>
 *   <li>Pro Dimension getrennt.</li>
 *   <li>Lesezugriffe aus den Render-Threads laufen ueber einen unveraenderlichen
 *       {@link LongOpenHashSet}-Schnappschuss (O(1), keine Allokation, thread-sicher).</li>
 * </ul>
 *
 * Alle schreibenden Methoden muessen auf dem Client-Thread aufgerufen werden.
 */
public final class HiddenBlockStore {
	/** Ein versteckter Block fuer die Anzeige in der GUI. */
	public record Entry(String dimension, BlockPos pos, String block) {
	}

	/** Intern gespeicherte Daten pro Position (Koordinaten bleiben erhalten, kein Entpacken noetig). */
	private record Hidden(int x, int y, int z, String block) {
	}

	private static final Path DIR = FabricLoader.getInstance().getConfigDir().resolve("blockhider").resolve("worlds");
	private static final LongOpenHashSet EMPTY = new LongOpenHashSet();

	/** Positionen der aktuellen Dimension. Wird nur komplett ersetzt, nie veraendert. */
	private static volatile LongOpenHashSet activeSnapshot = EMPTY;

	// Nur Client-Thread:
	private static final Map<String, Long2ObjectOpenHashMap<Hidden>> DATA = new TreeMap<>();
	private static String worldId = null;
	private static String activeDimension = null;
	private static ClientLevel trackedLevel = null;

	private HiddenBlockStore() {
	}

	// ------------------------------------------------------------------ Abfragen (Hot Path)

	public static boolean isHidden(BlockPos pos) {
		LongOpenHashSet snapshot = activeSnapshot;
		return !snapshot.isEmpty() && snapshot.contains(pos.asLong());
	}

	public static boolean isHidden(int x, int y, int z) {
		LongOpenHashSet snapshot = activeSnapshot;
		return !snapshot.isEmpty() && snapshot.contains(BlockPos.asLong(x, y, z));
	}

	/** Schreibgeschuetzter Schnappschuss der Positionen der aktuellen Dimension. Nicht veraendern! */
	public static LongOpenHashSet snapshot() {
		return activeSnapshot;
	}

	/** Positionen der aktuellen Dimension (Client-Thread), z.B. fuer Markierungen. */
	public static List<BlockPos> activePositions() {
		Long2ObjectOpenHashMap<Hidden> map = activeDimension == null ? null : DATA.get(activeDimension);
		if (map == null) {
			return List.of();
		}
		List<BlockPos> result = new ArrayList<>(map.size());
		for (Hidden h : map.values()) {
			result.add(new BlockPos(h.x(), h.y(), h.z()));
		}
		return result;
	}

	public static boolean hasHidden() {
		return !activeSnapshot.isEmpty();
	}

	// ------------------------------------------------------------------ Welt-Tracking

	/** Jeden Client-Tick aufrufen. Erkennt Welt- und Dimensionswechsel. */
	public static void tick(Minecraft mc) {
		ClientLevel level = mc.level;
		if (level == trackedLevel) {
			return;
		}
		trackedLevel = level;

		if (level == null) {
			worldId = null;
			activeDimension = null;
			DATA.clear();
			activeSnapshot = EMPTY;
			return;
		}

		String id = computeWorldId(mc);
		if (!id.equals(worldId)) {
			worldId = id;
			load(id);
		}

		activeDimension = level.dimension().identifier().toString();
		rebuildSnapshot();

		if (!activeSnapshot.isEmpty()) {
			// Schon geladene Chunks muessen mit der Filterung neu gebaut werden.
			mc.levelExtractor.allChanged();
		}
	}

	private static String computeWorldId(Minecraft mc) {
		var server = mc.getSingleplayerServer();
		if (server != null) {
			return "sp_" + safe(server.getWorldData().getLevelName());
		}
		ServerData serverData = mc.getCurrentServer();
		if (serverData != null) {
			return "mp_" + safe(serverData.ip);
		}
		return "unknown";
	}

	/** Dateisicherer Name, mit Hash, damit z.B. "My World" und "My_World" nicht kollidieren. */
	private static String safe(String raw) {
		String text = raw == null ? "null" : raw;
		String cleaned = text.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9._-]", "_");
		if (cleaned.length() > 80) {
			cleaned = cleaned.substring(0, 80);
		}
		return cleaned + "-" + String.format("%08x", text.hashCode());
	}

	// ------------------------------------------------------------------ Aendern

	/** Versteckt genau diese Position. */
	public static boolean hide(Minecraft mc, BlockPos pos) {
		ClientLevel level = mc.level;
		if (level == null || activeDimension == null) {
			return false;
		}

		BlockPos fixed = pos.immutable();
		String block = BuiltInRegistries.BLOCK.getKey(level.getBlockState(fixed).getBlock()).toString();
		DATA.computeIfAbsent(activeDimension, key -> new Long2ObjectOpenHashMap<>())
				.put(fixed.asLong(), new Hidden(fixed.getX(), fixed.getY(), fixed.getZ(), block));

		changed(mc, fixed, true);
		return true;
	}

	/** Macht genau diese Position in der angegebenen Dimension wieder sichtbar. */
	public static void unhide(Minecraft mc, String dimension, BlockPos pos) {
		Long2ObjectOpenHashMap<Hidden> map = DATA.get(dimension);
		if (map == null || map.remove(pos.asLong()) == null) {
			return;
		}
		if (map.isEmpty()) {
			DATA.remove(dimension);
		}
		changed(mc, pos, dimension.equals(activeDimension));
	}

	/** Macht alle Bloecke dieser Welt/dieses Servers wieder sichtbar. */
	public static void unhideAll(Minecraft mc) {
		DATA.clear();
		rebuildSnapshot();
		save();
		BlockHiderApi.fireChanged();
		if (mc.levelExtractor != null) {
			mc.levelExtractor.allChanged();
		}
	}

	private static void changed(Minecraft mc, BlockPos pos, boolean inActiveDimension) {
		rebuildSnapshot();
		save();
		if (inActiveDimension && mc.levelExtractor != null) {
			// Block plus Nachbarn neu bauen (Nachbarflaechen muessen sich anpassen).
			mc.levelExtractor.setBlocksDirty(
					pos.getX() - 1, pos.getY() - 1, pos.getZ() - 1,
					pos.getX() + 1, pos.getY() + 1, pos.getZ() + 1);
		}
		BlockHiderApi.fireChanged();
	}

	private static void rebuildSnapshot() {
		Long2ObjectOpenHashMap<Hidden> map = activeDimension == null ? null : DATA.get(activeDimension);
		if (map == null || map.isEmpty()) {
			activeSnapshot = EMPTY;
		} else {
			activeSnapshot = new LongOpenHashSet(map.keySet());
		}
	}

	/** Alle versteckten Bloecke dieser Welt, sortiert nach Dimension und Koordinaten. */
	public static List<Entry> entries() {
		List<Entry> result = new ArrayList<>();
		for (Map.Entry<String, Long2ObjectOpenHashMap<Hidden>> dim : DATA.entrySet()) {
			for (Long2ObjectMap.Entry<Hidden> e : dim.getValue().long2ObjectEntrySet()) {
				Hidden h = e.getValue();
				result.add(new Entry(dim.getKey(), new BlockPos(h.x(), h.y(), h.z()), h.block()));
			}
		}
		result.sort(Comparator
				.comparing(Entry::dimension)
				.thenComparingInt(e -> e.pos().getX())
				.thenComparingInt(e -> e.pos().getY())
				.thenComparingInt(e -> e.pos().getZ()));
		return result;
	}

	public static String activeDimension() {
		return activeDimension;
	}

	// ------------------------------------------------------------------ Speichern / Laden

	private static void load(String id) {
		DATA.clear();
		Path file = DIR.resolve(id + ".json");
		if (!Files.isRegularFile(file)) {
			return;
		}

		try (Reader reader = Files.newBufferedReader(file)) {
			JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
			JsonObject dimensions = root.getAsJsonObject("dimensions");
			for (Map.Entry<String, JsonElement> dim : dimensions.entrySet()) {
				Long2ObjectOpenHashMap<Hidden> map = new Long2ObjectOpenHashMap<>();
				for (JsonElement element : dim.getValue().getAsJsonArray()) {
					JsonObject o = element.getAsJsonObject();
					int x = o.get("x").getAsInt();
					int y = o.get("y").getAsInt();
					int z = o.get("z").getAsInt();
					String block = o.has("block") ? o.get("block").getAsString() : "unknown";
					map.put(BlockPos.asLong(x, y, z), new Hidden(x, y, z, block));
				}
				if (!map.isEmpty()) {
					DATA.put(dim.getKey(), map);
				}
			}
		} catch (Exception e) {
			// Defekte Datei: Backup anlegen, leer weitermachen, nie abstuerzen.
			DATA.clear();
			BlockHiderClient.LOGGER.warn("Defekte Datei {}, lege Backup an und starte leer.", file, e);
			try {
				Files.move(file, file.resolveSibling(file.getFileName() + ".broken-" + System.currentTimeMillis()),
						StandardCopyOption.REPLACE_EXISTING);
			} catch (IOException moveError) {
				BlockHiderClient.LOGGER.warn("Backup fehlgeschlagen.", moveError);
			}
		}
	}

	private static void save() {
		if (worldId == null) {
			return;
		}

		JsonObject root = new JsonObject();
		root.addProperty("version", 1);
		JsonObject dimensions = new JsonObject();
		for (Map.Entry<String, Long2ObjectOpenHashMap<Hidden>> dim : DATA.entrySet()) {
			JsonArray array = new JsonArray();
			for (Long2ObjectMap.Entry<Hidden> e : dim.getValue().long2ObjectEntrySet()) {
				Hidden h = e.getValue();
				JsonObject o = new JsonObject();
				o.addProperty("x", h.x());
				o.addProperty("y", h.y());
				o.addProperty("z", h.z());
				o.addProperty("block", h.block());
				array.add(o);
			}
			dimensions.add(dim.getKey(), array);
		}
		root.add("dimensions", dimensions);

		Path file = DIR.resolve(worldId + ".json");
		Path tmp = DIR.resolve(worldId + ".json.tmp");
		try {
			Files.createDirectories(DIR);
			try (Writer writer = Files.newBufferedWriter(tmp)) {
				new GsonBuilder().setPrettyPrinting().create().toJson(root, writer);
			}
			Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			BlockHiderClient.LOGGER.warn("Konnte {} nicht speichern.", file, e);
		}
	}
}
