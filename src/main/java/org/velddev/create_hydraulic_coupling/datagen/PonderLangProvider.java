package org.velddev.create_hydraulic_coupling.datagen;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import net.createmod.ponder.foundation.PonderIndex;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import org.velddev.create_hydraulic_coupling.Main;
import org.velddev.create_hydraulic_coupling.client.ponder.CouplerPonderPlugin;

import org.slf4j.Logger;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;

/**
 * Writes the Ponder scene texts into the hand-written {@code en_us.json}.
 * <p>
 * Outside Ponder's editing mode (i.e. for players), scene texts are read from the lang file, not from the code.
 * This provider compiles the scenes like Ponder does, then rewrites the lang file: every
 * {@code create_hydraulic_coupling.ponder.*} key is replaced by the generated ones (appended at the end, sorted),
 * every other entry is kept as is, in its order.
 * <p>
 * It edits the source file in place (path given by the data run, see build.gradle) rather than writing to
 * {@code src/generated}, where a second {@code en_us.json} would clash with the hand-written one.
 * Run {@code ./gradlew runData} after changing a scene's text.
 */
public class PonderLangProvider implements DataProvider {

    public static final String LANG_FILE_PROPERTY = Main.MODID + ".langFile";
    private static final String PONDER_PREFIX = Main.MODID + ".ponder.";
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    @Override
    public CompletableFuture<?> run(CachedOutput output) {
        return CompletableFuture.runAsync(() -> {
            try {
                update();
            } catch (IOException e) {
                throw new RuntimeException("Could not update the lang file", e);
            }
        });
    }

    private void update() throws IOException {
        String file = System.getProperty(LANG_FILE_PROPERTY);
        if (file == null)
            throw new IllegalStateException("System property " + LANG_FILE_PROPERTY + " is not set (see the data run in build.gradle)");
        Path path = Path.of(file);

        Map<String, String> ponder = new TreeMap<>();
        PonderIndex.addPlugin(new CouplerPonderPlugin());
        PonderIndex.getLangAccess().provideLang(Main.MODID, ponder::put);

        JsonObject current = JsonParser.parseString(Files.readString(path, StandardCharsets.UTF_8)).getAsJsonObject();
        JsonObject merged = new JsonObject();
        for (Map.Entry<String, JsonElement> entry : current.entrySet())
            if (!entry.getKey().startsWith(PONDER_PREFIX))
                merged.add(entry.getKey(), entry.getValue());
        ponder.forEach(merged::addProperty);

        Files.writeString(path, GSON.toJson(merged) + "\n", StandardCharsets.UTF_8);
        LOGGER.info("Wrote {} Ponder lang entries to {}", ponder.size(), path);
    }

    @Override
    public String getName() {
        return "Ponder lang (" + Main.MODID + ")";
    }
}
