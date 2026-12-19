package com.heroweight.usertest;

import static org.assertj.core.api.Assertions.assertThat;

import com.heroweight.TestcontainersConfiguration;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.BeanFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

/**
 * The players of the user test can be prepared, end up in the states the script needs, and leave
 * data the health checks have nothing to say about. {@link Preparation} looks at both and fails
 * otherwise. It runs against a database of its own, because it plays with the clock.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("user-test")
@Import({TestcontainersConfiguration.class, PreparationConfiguration.class})
class PreparedPlayersTests {

    @Value("${local.server.port}")
    int port;

    @Autowired
    BeanFactory service;

    @Test
    void everyPlayerIsInTheStateTheScriptStartsFrom() throws IOException {
        // Midday, so that the test does not depend on when it runs.
        ZoneId zone = ZoneId.of("Europe/Stockholm");
        Cast cast = Preparation.run(service, port, LocalDate.now(zone).atTime(12, 0).atZone(zone).toInstant(), zone);

        String script = Files.readString(Path.of("../docs/user-test.md"));
        assertThat(cast.players())
                .as("players the script never uses")
                .allSatisfy(player -> assertThat(script).contains("`" + player.name + "`"));
    }
}
