package dev.blockhider.config;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import net.fabricmc.loader.api.FabricLoader;

import dev.blockhider.BlockHiderClient;

/**
 * Einstellungen des Mods. Gespeichert in {@code config/blockhider.json}.
 * Die Tasten werden NICHT hier gespeichert, sondern in den normalen
 * Minecraft-Steuerungseinstellungen (Optionen > Steuerung > Tasten).
 */
public final class BlockHiderConfig {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("blockhider.json");

	private static BlockHiderConfig instance = new BlockHiderConfig();

	/** Rechtsklick auf einen Block versteckt ihn (an/aus). */
	public boolean hideOnRightClick = true;
	/** Kurze Meldung in der Actionbar beim Verstecken. */
	public boolean feedback = true;
	/** Versteckte Positionen fuer andere Mods (Block-ESP) ueber die API sperren. */
	public boolean espProtection = true;
	/** Versteckte Bloecke mit kleinen Partikeln markieren. */
	public boolean markHiddenBlocks = false;
	/** Abbau- und Bruch-Partikel versteckter Bloecke unterdruecken. */
	public boolean suppressParticles = true;

	private BlockHiderConfig() {
	}

	public static BlockHiderConfig get() {
		return instance;
	}

	public static void load() {
		if (!Files.isRegularFile(FILE)) {
			save();
			return;
		}

		try (Reader reader = Files.newBufferedReader(FILE)) {
			BlockHiderConfig loaded = GSON.fromJson(reader, BlockHiderConfig.class);
			if (loaded != null) {
				instance = loaded;
			}
		} catch (Exception e) {
			// Defekte Datei: nicht abstuerzen, Standardwerte verwenden und neu schreiben.
			BlockHiderClient.LOGGER.warn("Konnte {} nicht lesen, verwende Standardwerte.", FILE, e);
			instance = new BlockHiderConfig();
			save();
		}
	}

	public static void save() {
		try {
			Files.createDirectories(FILE.getParent());
			try (Writer writer = Files.newBufferedWriter(FILE)) {
				GSON.toJson(instance, writer);
			}
		} catch (IOException e) {
			BlockHiderClient.LOGGER.warn("Konnte {} nicht speichern.", FILE, e);
		}
	}
}
