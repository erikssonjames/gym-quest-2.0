package com.heroweight.recap;

import static org.assertj.core.api.Assertions.assertThat;

import com.heroweight.recap.weekly.Contents;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * A report that was stored once is read for years. This one is written as a report of the first version
 * was: if a field of what a report keeps is renamed or taken away, it no longer reads the same.
 */
class ContentsTests {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Test
    void aStoredReportIsReadAsItWasWritten() throws IOException {
        String stored = Files.readString(Path.of("src/test/resources/recap/contents.json"));
        Contents contents = Contents.fromJson(stored);

        assertThat(contents.training().improvements().getFirst().now().value()).isEqualByComparingTo("102");
        assertThat(contents.xp().after().xpToNext()).isEqualTo(420);
        assertThat(contents.rewards().next().getFirst().target()).isEqualTo(25);
        JsonNode written = JSON.readTree(contents.toJson());
        assertThat(written)
                .as("what a report keeps changed shape; a report written before would not be read the same")
                .isEqualTo(JSON.readTree(stored));
    }
}
