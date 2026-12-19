package com.heroweight.platform;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import org.springframework.http.HttpStatus;

/**
 * The words nobody may post. Whatever one player writes for others to read (a comment, a
 * username, a display name) is checked here before it is stored.
 *
 * <p>This is the first of three layers and the crudest: it stops the words that are never meant
 * well, and nothing else. What it lets through, other players report, and a reviewer decides
 * ({@code docs/decisions/0036}). It matches whole words, so "Scunthorpe" and "grape" pass, and it
 * reads through the usual disguises: capitals, accents, and digits standing in for letters.
 *
 * <p>The list is {@code src/main/resources/wording/refused.txt}. A change to it takes effect with
 * the next deploy and does nothing about what was written before.
 */
public final class Wording {

    private static final Set<String> REFUSED = load();

    private Wording() {}

    /** Whether the text has a word in it that is on the list. */
    public static boolean isRefused(String text) {
        if (text == null || text.isBlank()) {
            return false;
        }
        for (String word : plain(text).split("[^a-z]+")) {
            if (REFUSED.contains(word) || (word.endsWith("s") && REFUSED.contains(word.substring(0, word.length() - 1)))) {
                return true;
            }
        }
        return false;
    }

    /** Refuses the text with {@code wording_refused} when it has such a word in it. */
    public static void check(String text) {
        if (isRefused(text)) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST, "wording_refused", "That has a word in it that is not allowed on HeroWeight.");
        }
    }

    /** Lower case, without accents, with the digits and signs people write letters with read as those letters. */
    private static String plain(String text) {
        String folded = Normalizer.normalize(text, Normalizer.Form.NFKD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT);
        StringBuilder plain = new StringBuilder(folded.length());
        for (int i = 0; i < folded.length(); i++) {
            char c = folded.charAt(i);
            plain.append(
                    switch (c) {
                        case '0' -> 'o';
                        case '1' -> 'i';
                        case '3' -> 'e';
                        case '4' -> 'a';
                        case '5', '$' -> 's';
                        case '7' -> 't';
                        // Inside a word it stands for an "a". In front of one it is a mention.
                        case '@' -> i > 0 && Character.isLetter(folded.charAt(i - 1)) ? 'a' : c;
                        default -> c;
                    });
        }
        return plain.toString();
    }

    private static Set<String> load() {
        Set<String> words = new HashSet<>();
        try (InputStream in = Wording.class.getResourceAsStream("/wording/refused.txt")) {
            if (in == null) {
                throw new IllegalStateException("wording/refused.txt is missing");
            }
            BufferedReader lines = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            for (String line = lines.readLine(); line != null; line = lines.readLine()) {
                String word = line.strip().toLowerCase(Locale.ROOT);
                if (!word.isEmpty() && !word.startsWith("#")) {
                    words.add(word);
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return Set.copyOf(words);
    }
}
