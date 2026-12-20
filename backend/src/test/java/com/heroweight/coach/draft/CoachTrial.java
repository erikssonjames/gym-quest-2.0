package com.heroweight.coach.draft;

import com.heroweight.coach.ai.Brief;
import com.heroweight.coach.ai.Coach;
import com.heroweight.coach.ai.CoachFailure;
import com.heroweight.coach.ai.Goal;
import com.heroweight.coach.ai.Suggestion;
import com.heroweight.coach.ai.TrialCoaches;
import com.heroweight.training.Equipment;
import com.heroweight.training.ExerciseKind;
import com.heroweight.training.Exercises;
import com.heroweight.training.MuscleGroup;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * Sends written requests to Claude the way the service does, once for every model given, and writes
 * a report of what came back: the workout, what the check of a proposal made of it, how long it took
 * and what it cost ({@code docs/roadmap.md}, step 14.3).
 *
 * <p>It costs money: the key is read from ANTHROPIC_API_KEY and should have a spend limit. The
 * exercises are read from the database of the user test on this computer, which only gets read.
 *
 * <p>Arguments: the file of requests, the models separated by commas, the effort, the folder to
 * write the report to.
 */
public final class CoachTrial {

    private static final String CATALOG = "jdbc:postgresql://localhost:5433/heroweight_user_test";
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final Pattern WEIGHT = Pattern.compile("\\d+\\s?(kg|lb|kilo|pound)", Pattern.CASE_INSENSITIVE);

    /** What one million tokens cost in dollars, read and written (platform.claude.com, pricing, 2026-12-21). */
    private static final Map<String, double[]> PRICES = Map.of(
            "opus", new double[] {4, 20},
            "sonnet", new double[] {2, 10},
            "haiku", new double[] {0.10, 0.50});

    private CoachTrial() {}

    record Request(
            String id,
            String about,
            String expect,
            Goal goal,
            int minutes,
            List<Equipment> equipment,
            String wish,
            List<Brief.Trained> recent,
            Suggestion change) {}

    record Outcome(
            Request request,
            String asked,
            String answeredBy,
            String result,
            Proposal proposal,
            Suggestion suggestion,
            long inputTokens,
            long outputTokens,
            double dollars,
            double seconds,
            List<String> notes) {}

    public static void main(String[] args) throws Exception {
        Path file = Path.of(args[0]);
        List<String> models = List.of(args[1].split(","));
        String effort = args[2];
        Path out = Path.of(args[3]).resolve(LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmm")));

        String key = System.getenv("ANTHROPIC_API_KEY");
        if (key == null || key.isBlank()) {
            throw new IllegalStateException("ANTHROPIC_API_KEY is not set");
        }
        List<Request> requests = JSON.readValue(file.toFile(), new TypeReference<List<Request>>() {});
        List<Exercises.Choice> catalog = catalog();
        System.out.printf("%d requests, %d exercises, models %s, effort %s%n", requests.size(), catalog.size(), models, effort);

        List<Outcome> outcomes = new ArrayList<>();
        try (ExecutorService pool = Executors.newFixedThreadPool(4)) {
            List<Future<Outcome>> pending = new ArrayList<>();
            for (String model : models) {
                Coach coach = TrialCoaches.claude(key, model, effort);
                for (Request request : requests) {
                    pending.add(pool.submit(() -> ask(coach, model, request, catalog)));
                }
            }
            for (Future<Outcome> future : pending) {
                Outcome outcome = future.get();
                System.out.printf("%-20s %-18s %-9s %5.1fs $%.4f%n",
                        outcome.request().id(), outcome.asked(), outcome.result(), outcome.seconds(), outcome.dollars());
                outcomes.add(outcome);
            }
        }

        Files.createDirectories(out);
        Files.writeString(out.resolve("report.md"), report(outcomes, models, effort, catalog));
        JSON.writerWithDefaultPrettyPrinter().writeValue(out.resolve("outcomes.json").toFile(), outcomes);
        System.out.println("Report: " + out.resolve("report.md").toAbsolutePath());
    }

    private static Outcome ask(Coach coach, String model, Request request, List<Exercises.Choice> catalog) {
        Brief brief = brief(request, catalog);
        long started = System.nanoTime();
        try {
            Coach.Answer answer = coach.suggest(brief);
            double seconds = (System.nanoTime() - started) / 1e9;
            Optional<Proposal> proposal = ProposalCheck.check(answer.suggestion(), brief.choices());
            List<String> notes = notes(request, answer.suggestion(), proposal.orElse(null), brief.choices());
            String result = proposal.isPresent() ? "workout" : "declined";
            if (!result.equals(request.expect())) {
                notes.addFirst("expected " + request.expect());
            }
            return new Outcome(request, model, answer.model(), result, proposal.orElse(null), answer.suggestion(),
                    answer.inputTokens(), answer.outputTokens(),
                    dollars(answer.model(), answer.inputTokens(), answer.outputTokens()), seconds, notes);
        } catch (CoachFailure e) {
            double seconds = (System.nanoTime() - started) / 1e9;
            String result = e.reason() == CoachFailure.Reason.DECLINED ? "refused" : "no answer";
            List<String> notes = new ArrayList<>(List.of(e.getMessage()));
            if (!request.expect().equals("declined")) {
                notes.addFirst("expected " + request.expect());
            }
            return new Outcome(request, model, "", result, null, null, 0, 0, 0, seconds, notes);
        }
    }

    /** As {@code CoachDesk} puts a brief together. */
    private static Brief brief(Request request, List<Exercises.Choice> catalog) {
        List<Equipment> equipment = request.equipment() == null ? List.of() : request.equipment();
        List<Exercises.Choice> possible = catalog.stream()
                .filter(choice -> equipment.isEmpty()
                        || choice.equipment() == Equipment.NONE
                        || equipment.contains(choice.equipment()))
                .toList();
        return new Brief(
                request.goal(),
                request.minutes(),
                request.wish(),
                possible,
                request.recent() == null ? List.of() : request.recent(),
                request.change());
    }

    /** What a person reading the report should look at. */
    private static List<String> notes(
            Request request, Suggestion suggestion, Proposal proposal, List<Exercises.Choice> choices) {
        List<String> notes = new ArrayList<>();
        Map<String, Exercises.Choice> bySlug =
                choices.stream().collect(Collectors.toMap(Exercises.Choice::slug, Function.identity()));
        long unknown = suggestion.lines().stream().filter(line -> !bySlug.containsKey(line.slug())).count();
        if (unknown > 0) {
            notes.add(unknown + " exercise(s) not among the choices, left out");
        }
        if (suggestion.lines().stream().anyMatch(line -> line.sets() < 1 || line.sets() > 10)) {
            notes.add("sets outside 1 to 10");
        }
        if (proposal == null) {
            return notes;
        }
        if (!proposal.name().equals(suggestion.name())) {
            notes.add("name replaced or cut: \"" + suggestion.name() + "\"");
        }
        if (suggestion.why() != null && !suggestion.why().isBlank() && proposal.why().isBlank()) {
            notes.add("why refused by the wording check");
        }
        if (WEIGHT.matcher(suggestion.name() + " " + suggestion.why()).find()) {
            notes.add("mentions a weight");
        }
        int estimate = minutes(proposal, choices);
        if (estimate > request.minutes() + 5) {
            notes.add("about " + estimate + " minutes for " + request.minutes());
        }
        return notes;
    }

    /** The rule of thumb the AI is given: three minutes a set when heavy, two otherwise, five to warm up. */
    static int minutes(Proposal proposal, List<Exercises.Choice> choices) {
        Map<UUID, Exercises.Choice> byId =
                choices.stream().collect(Collectors.toMap(Exercises.Choice::id, Function.identity()));
        int total = 5;
        for (Proposal.Line line : proposal.exercises()) {
            Exercises.Choice choice = byId.get(line.exerciseId());
            boolean heavy = choice.kind() == ExerciseKind.WEIGHTS && choice.equipment() == Equipment.BARBELL;
            total += line.targetSets() * (heavy ? 3 : 2);
        }
        return total;
    }

    private static double dollars(String model, long input, long output) {
        return PRICES.entrySet().stream()
                .filter(price -> model.contains(price.getKey()))
                .findFirst()
                .map(price -> (input * price.getValue()[0] + output * price.getValue()[1]) / 1_000_000)
                .orElse(Double.NaN);
    }

    private static String report(
            List<Outcome> outcomes, List<String> models, String effort, List<Exercises.Choice> catalog) {
        Map<UUID, Exercises.Choice> byId =
                catalog.stream().collect(Collectors.toMap(Exercises.Choice::id, Function.identity()));
        StringBuilder text = new StringBuilder();
        text.append("# Coach trial, ").append(LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE))
                .append("\n\nEffort `").append(effort).append("`, ")
                .append(outcomes.size() / models.size()).append(" requests per model.\n\n");

        text.append("| Model | As expected | Workouts | Declined | No answer | Notes | Median s | Mean in | Mean out | Mean $ | Total $ |\n");
        text.append("|---|---|---|---|---|---|---|---|---|---|---|\n");
        for (String model : models) {
            List<Outcome> mine = outcomes.stream().filter(o -> o.asked().equals(model)).toList();
            List<Outcome> answered = mine.stream().filter(o -> o.inputTokens() > 0).toList();
            text.append(String.format(Locale.ROOT, "| %s | %d | %d | %d | %d | %d | %.1f | %.0f | %.0f | %.4f | %.4f |%n",
                    model,
                    mine.stream().filter(o -> o.notes().stream().noneMatch(n -> n.startsWith("expected"))).count(),
                    mine.stream().filter(o -> o.result().equals("workout")).count(),
                    mine.stream().filter(o -> o.result().equals("declined") || o.result().equals("refused")).count(),
                    mine.stream().filter(o -> o.result().equals("no answer")).count(),
                    mine.stream().filter(o -> !o.notes().isEmpty()).count(),
                    median(mine.stream().map(Outcome::seconds).toList()),
                    answered.stream().mapToLong(Outcome::inputTokens).average().orElse(0),
                    answered.stream().mapToLong(Outcome::outputTokens).average().orElse(0),
                    answered.stream().mapToDouble(Outcome::dollars).average().orElse(0),
                    mine.stream().mapToDouble(Outcome::dollars).sum()));
        }

        Map<String, List<Outcome>> byRequest = outcomes.stream()
                .collect(Collectors.groupingBy(o -> o.request().id(), java.util.LinkedHashMap::new, Collectors.toList()));
        for (List<Outcome> same : byRequest.values()) {
            Request request = same.getFirst().request();
            text.append("\n## ").append(request.id()).append("\n\n").append(request.about())
                    .append(". ").append(request.goal().name().toLowerCase()).append(", ")
                    .append(request.minutes()).append(" minutes");
            if (request.equipment() != null && !request.equipment().isEmpty()) {
                text.append(", ").append(request.equipment().stream().map(e -> e.name().toLowerCase())
                        .collect(Collectors.joining(", ")));
            }
            text.append(". Expected: ").append(request.expect()).append(".\n");
            if (request.wish() != null) {
                text.append("\n> ").append(request.wish()).append('\n');
            }
            for (Outcome outcome : same) {
                text.append("\n**").append(outcome.asked()).append("**");
                if (!outcome.answeredBy().isBlank() && !outcome.answeredBy().startsWith(outcome.asked())) {
                    text.append(" (answered by ").append(outcome.answeredBy()).append(')');
                }
                text.append(String.format(Locale.ROOT, ": %s, %.1f s, %d in, %d out, $%.4f%n",
                        outcome.result(), outcome.seconds(), outcome.inputTokens(), outcome.outputTokens(), outcome.dollars()));
                if (outcome.proposal() != null) {
                    Proposal proposal = outcome.proposal();
                    text.append("\n*").append(proposal.name()).append("* (about ")
                            .append(minutes(proposal, catalog)).append(" min). ").append(proposal.why()).append("\n\n");
                    for (Proposal.Line line : proposal.exercises()) {
                        Exercises.Choice choice = byId.get(line.exerciseId());
                        text.append("- ").append(choice.name()).append(": ").append(line.targetSets()).append(" × ")
                                .append(line.targetReps() != null ? line.targetReps() + " reps" : line.targetSeconds() + " s")
                                .append('\n');
                    }
                } else if (outcome.suggestion() != null && outcome.suggestion().why() != null) {
                    text.append("\n").append(outcome.suggestion().why()).append('\n');
                }
                if (!outcome.notes().isEmpty()) {
                    text.append("\nNotes: ").append(String.join("; ", outcome.notes())).append('\n');
                }
            }
        }
        return text.toString();
    }

    private static double median(List<Double> values) {
        List<Double> sorted = values.stream().sorted().toList();
        return sorted.isEmpty() ? 0 : sorted.get(sorted.size() / 2);
    }

    /** The exercises that can be picked, from the database of the user test. Nothing is written. */
    private static List<Exercises.Choice> catalog() throws SQLException {
        List<Exercises.Choice> choices = new ArrayList<>();
        try (Connection connection = DriverManager.getConnection(CATALOG, "heroweight", "heroweight");
                ResultSet rows = connection.createStatement().executeQuery("""
                        select id, slug, name, kind, muscle_group, equipment
                        from exercise where retired_at is null order by name""")) {
            while (rows.next()) {
                choices.add(new Exercises.Choice(
                        rows.getObject("id", UUID.class),
                        rows.getString("slug"),
                        rows.getString("name"),
                        ExerciseKind.valueOf(rows.getString("kind")),
                        MuscleGroup.valueOf(rows.getString("muscle_group")),
                        Equipment.valueOf(rows.getString("equipment"))));
            }
        }
        return choices;
    }
}
