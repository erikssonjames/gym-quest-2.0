package com.heroweight.platform.legal;

import com.heroweight.platform.ApiException;
import com.heroweight.platform.HeroWeightProperties;
import com.heroweight.platform.LegalDocuments;
import io.swagger.v3.oas.annotations.Hidden;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.HtmlUtils;

/**
 * The pages people read without an account, and the stores link to: the privacy policy, the
 * terms, how to have an account deleted, and where to ask for help. They are public
 * ({@code identity.session.SecurityConfig}) and not part of the API document.
 *
 * <p>Each page is a file of plain HTML under {@code src/main/resources/legal}, written to be read
 * and changed by a person: headings, paragraphs and lists, nothing else. This class puts it in
 * the one layout and fills in what is a setting and not a sentence: the contact address, the
 * minimum age and the version. The app opens the same pages, so there is one text.
 *
 * <p>A change to the terms that players have to agree to again needs a new
 * {@link LegalDocuments#TERMS_VERSION}.
 */
@RestController
@Hidden
class LegalPages {

    private record Page(String title, String version) {}

    private static final Map<String, Page> PAGES = new LinkedHashMap<>();

    static {
        PAGES.put("privacy", new Page("Privacy policy", LegalDocuments.PRIVACY_VERSION));
        PAGES.put("terms", new Page("Terms of use", LegalDocuments.TERMS_VERSION));
        PAGES.put("delete-account", new Page("Deleting your account", null));
        PAGES.put("support", new Page("Help and contact", null));
    }

    private final Map<String, String> rendered = new LinkedHashMap<>();

    LegalPages(HeroWeightProperties properties) {
        HeroWeightProperties.Legal legal = properties.legal();
        PAGES.forEach((name, page) -> rendered.put(name, layout(page, fill(read(name), page, legal))));
        StringBuilder links = new StringBuilder("<p>What HeroWeight asks of you, and what it does with your data.</p>\n<ul>\n");
        PAGES.forEach((name, page) -> links.append("<li><a href=\"/legal/")
                .append(name)
                .append("\">")
                .append(page.title())
                .append("</a></li>\n"));
        rendered.put("", layout(new Page("HeroWeight", null), links.append("</ul>\n").toString()));
    }

    @GetMapping(value = {"/legal", "/legal/"}, produces = MediaType.TEXT_HTML_VALUE)
    ResponseEntity<String> index() {
        return page("");
    }

    @GetMapping(value = "/legal/{name}", produces = MediaType.TEXT_HTML_VALUE)
    ResponseEntity<String> page(@PathVariable String name) {
        String html = rendered.get(name);
        if (html == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "page_not_found", "There is no such page.");
        }
        return ResponseEntity.ok()
                .contentType(new MediaType(MediaType.TEXT_HTML, StandardCharsets.UTF_8))
                .cacheControl(CacheControl.maxAge(Duration.ofHours(1)).cachePublic())
                .body(html);
    }

    private static String read(String name) {
        try (InputStream in = LegalPages.class.getResourceAsStream("/legal/" + name + ".html")) {
            if (in == null) {
                throw new IllegalStateException("legal/" + name + ".html is missing");
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String fill(String text, Page page, HeroWeightProperties.Legal legal) {
        String contact = HtmlUtils.htmlEscape(legal.contactEmail());
        return text.replace("{{contact}}", "<a href=\"mailto:" + contact + "\">" + contact + "</a>")
                .replace("{{minimumAge}}", Integer.toString(legal.minimumAge()))
                .replace("{{version}}", page.version() == null ? "" : page.version());
    }

    // The colours are the design tokens of the app (mobile/src/global.css), in both themes.
    private static String layout(Page page, String body) {
        return """
                <!doctype html>
                <html lang="en">
                <head>
                <meta charset="utf-8">
                <meta name="viewport" content="width=device-width, initial-scale=1">
                <meta name="color-scheme" content="light dark">
                <title>%1$s · HeroWeight</title>
                <style>
                :root { --bg: #f5f6f8; --card: #ffffff; --text: #101418; --muted: #5b6573; --border: #dde1e7; --primary: #0b7285; }
                @media (prefers-color-scheme: dark) {
                  :root { --bg: #0d1014; --card: #161b21; --text: #f1f3f5; --muted: #8b96a3; --border: #2a323c; --primary: #3bc9db; }
                }
                * { box-sizing: border-box; }
                body { margin: 0; background: var(--bg); color: var(--text); line-height: 1.6;
                  font: 16px/1.6 -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, Helvetica, Arial, sans-serif; }
                main { max-width: 44rem; margin: 0 auto; padding: 1.5rem 1rem 4rem; }
                header { display: flex; justify-content: space-between; align-items: baseline; gap: 1rem; margin-bottom: 1rem; }
                header a { color: var(--primary); font-weight: 700; text-decoration: none; letter-spacing: .02em; }
                header span { color: var(--muted); font-size: .875rem; }
                article { background: var(--card); border: 1px solid var(--border); border-radius: 16px; padding: 1.5rem; }
                h1 { font-size: 1.75rem; line-height: 1.2; margin: 0 0 1rem; }
                h2 { font-size: 1.125rem; margin: 2rem 0 .5rem; }
                p, ul, table { margin: 0 0 1rem; }
                ul { padding-left: 1.25rem; }
                li { margin-bottom: .375rem; }
                a { color: var(--primary); }
                .lead { color: var(--muted); }
                table { width: 100%%; border-collapse: collapse; font-size: .9375rem; }
                th, td { text-align: left; vertical-align: top; padding: .5rem .75rem .5rem 0; border-top: 1px solid var(--border); }
                th { color: var(--muted); font-weight: 600; border-top: 0; }
                /* On a phone three columns leave no room to read: a row becomes a block of its own. */
                @media (max-width: 640px) {
                  tr:first-child { display: none; }
                  tr, td { display: block; }
                  tr { border-top: 1px solid var(--border); padding: .75rem 0; }
                  td { border: 0; padding: 0 0 .375rem; }
                  td:nth-child(2)::before { content: 'Why: '; color: var(--muted); }
                  td:nth-child(3)::before { content: 'Our ground for it: '; color: var(--muted); }
                }
                </style>
                </head>
                <body>
                <main>
                <header><a href="/legal">HeroWeight</a><span>%2$s</span></header>
                <article>
                <h1>%1$s</h1>
                %3$s
                </article>
                </main>
                </body>
                </html>
                """
                .formatted(page.title(), page.version() == null ? "" : "Version " + page.version(), body);
    }
}
