package com.heroweight.usertest;

import com.heroweight.HeroWeightApplication;
import com.heroweight.support.TestApi;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import org.springframework.boot.Banner;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.context.TypeExcludeFilter;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.type.classreading.MetadataReader;
import org.springframework.core.type.classreading.MetadataReaderFactory;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.S3Object;

/**
 * Prepares the players of the user test: {@code ./gradlew preparePlayers}. It needs the services of
 * {@code docker compose up -d} and nothing else.
 *
 * <p>The players get a database and a bucket of their own, next to the ones of everyday
 * development, which are left alone. They are prepared in a new database that takes the place of
 * the old one at the very end, so a backend that runs on it carries on with the new players, and a
 * preparation that fails leaves the old ones as they were.
 *
 * <p>It only ever talks to this computer. There is no setting for another database, on purpose.
 */
public final class PreparePlayers {

    private static final String SERVER = "jdbc:postgresql://localhost:5433/";

    /** Who the database of docker compose belongs to. The password is the same word. */
    private static final String USER = "heroweight";

    private static final String DATABASE = "heroweight_user_test";
    private static final String NEXT = DATABASE + "_next";
    private static final String BUCKET = "heroweight-user-test";

    private PreparePlayers() {}

    public static void main(String[] args) throws SQLException {
        Instant now = Instant.now();
        sql("drop database if exists " + NEXT + " with (force)", "create database " + NEXT);

        Cast cast;
        try (ConfigurableApplicationContext service = start()) {
            S3Client store = service.getBean(S3Client.class);
            List<String> oldVideos = filesIn(store);
            int port = service.getEnvironment().getRequiredProperty("local.server.port", Integer.class);
            cast = Preparation.run(service.getBeanFactory(), port, now, ZoneId.systemDefault());
            oldVideos.forEach(key -> store.deleteObject(request -> request.bucket(BUCKET).key(key)));
        }
        sql(
                "drop database if exists " + DATABASE + " with (force)",
                "alter database " + NEXT + " rename to " + DATABASE);

        System.out.printf(
                "%nPrepared in %d seconds. Everybody's password, spaces included:%n%n  %s%n%n",
                Duration.between(now, Instant.now()).toSeconds(), TestApi.PASSWORD);
        cast.players().forEach(player -> System.out.printf("  %-22s %s%n", player.email(), player.purpose));
        System.out.printf("%nThe script to walk through is docs/user-test.md.%n");
    }

    /** The service as it is, on a free port, with the new database and the clock that can be set. */
    private static ConfigurableApplicationContext start() {
        return new SpringApplicationBuilder(HeroWeightApplication.class, PreparationConfiguration.class)
                .profiles("local", "user-test")
                .bannerMode(Banner.Mode.OFF)
                // The test doubles of the tests are on the class path too. None of them is wanted here.
                .initializers(context ->
                        context.getBeanFactory().registerSingleton("noTestDoubles", new NoTestDoubles()))
                .run(
                        "--server.port=0",
                        "--spring.datasource.url=" + SERVER + NEXT,
                        "--spring.datasource.username=" + USER,
                        "--spring.datasource.password=" + USER,
                        "--heroweight.media.storage.endpoint=http://localhost:9090",
                        "--heroweight.media.storage.public-endpoint=http://localhost:9090",
                        "--heroweight.media.storage.bucket=" + BUCKET,
                        "--sentry.dsn=",
                        "--logging.level.root=warn");
    }

    private static List<String> filesIn(S3Client store) {
        if (store.listBuckets().buckets().stream().noneMatch(bucket -> bucket.name().equals(BUCKET))) {
            store.createBucket(request -> request.bucket(BUCKET));
        }
        return store.listObjectsV2Paginator(request -> request.bucket(BUCKET)).contents().stream()
                .map(S3Object::key)
                .toList();
    }

    private static void sql(String... statements) throws SQLException {
        try (Connection connection = DriverManager.getConnection(SERVER + "postgres", USER, USER);
                Statement statement = connection.createStatement()) {
            for (String one : statements) {
                statement.execute(one);
            }
        }
    }

    /** Keeps the scan for the service's parts away from the configurations the tests import by hand. */
    private static final class NoTestDoubles extends TypeExcludeFilter {

        @Override
        public boolean match(MetadataReader reader, MetadataReaderFactory factory) {
            return reader.getAnnotationMetadata().hasAnnotation(TestConfiguration.class.getName());
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof NoTestDoubles;
        }

        @Override
        public int hashCode() {
            return NoTestDoubles.class.hashCode();
        }
    }
}
