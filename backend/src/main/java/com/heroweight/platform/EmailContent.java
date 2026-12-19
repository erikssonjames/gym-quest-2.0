package com.heroweight.platform;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.web.util.HtmlUtils;

/**
 * What an email says, written once and sent in two forms: a designed HTML email and the plain text
 * that mail clients fall back to. Sending both, with the same words, is also what spam filters
 * expect of a legitimate sender.
 *
 * <p>A module lists the parts in reading order:
 *
 * <pre>{@code
 * EmailContent.titled("Your sign-up code")
 *         .paragraph("Enter this code in the HeroWeight app to finish creating your account.")
 *         .code("339492")
 *         .finePrint("If you did not ask for this, you can ignore this email.");
 * }</pre>
 */
public final class EmailContent {

    // The light-theme values of the design tokens (mobile/src/global.css). An email cannot read
    // them from there, and mail clients do not reliably support a dark theme, so they are fixed here.
    private static final String BACKGROUND = "#f5f6f8";
    private static final String CARD = "#ffffff";
    private static final String BORDER = "#dde1e7";
    private static final String TEXT = "#101418";
    private static final String MUTED = "#5b6573";
    private static final String CODE_BACKGROUND = "#eceef2";
    private static final String PRIMARY = "#0b7285";
    private static final String FONT =
            "-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,Helvetica,Arial,sans-serif";

    private enum Kind {
        PARAGRAPH,
        CODE,
        FINE_PRINT
    }

    private record Part(Kind kind, String value) {}

    private final String title;
    private final List<Part> parts = new ArrayList<>();

    private EmailContent(String title) {
        this.title = title;
    }

    /** Starts an email. The title is its headline, and usually close to its subject. */
    public static EmailContent titled(String title) {
        return new EmailContent(title);
    }

    public EmailContent paragraph(String text) {
        parts.add(new Part(Kind.PARAGRAPH, text));
        return this;
    }

    /** A code the reader types into the app, set large so it can be read at a glance. */
    public EmailContent code(String code) {
        parts.add(new Part(Kind.CODE, code));
        return this;
    }

    /** What to do if the email was not expected. Shown smaller and quieter, at the end. */
    public EmailContent finePrint(String text) {
        parts.add(new Part(Kind.FINE_PRINT, text));
        return this;
    }

    /** The plain-text form: every part on its own paragraph, in order. */
    public String text() {
        return title
                + "\n\n"
                + parts.stream().map(Part::value).collect(Collectors.joining("\n\n"))
                + "\n\nHeroWeight\n";
    }

    /**
     * The HTML form. Laid out with tables and inline styles, because that is what mail clients
     * render dependably. Everything a module passed in is escaped.
     */
    public String html() {
        StringBuilder body = new StringBuilder();
        for (Part part : parts) {
            String value = HtmlUtils.htmlEscape(part.value());
            switch (part.kind()) {
                case PARAGRAPH -> body.append("<p style=\"margin:0 0 16px;font-size:15px;line-height:22px;color:")
                        .append(TEXT)
                        .append(";\">")
                        .append(value)
                        .append("</p>\n");
                case CODE -> body.append("<p style=\"margin:0 0 16px;padding:16px 8px;border-radius:12px;background-color:")
                        .append(CODE_BACKGROUND)
                        .append(";text-align:center;font-size:32px;line-height:38px;font-weight:800;letter-spacing:8px;color:")
                        .append(TEXT)
                        .append(";\">")
                        .append(value)
                        .append("</p>\n");
                case FINE_PRINT -> body.append("<p style=\"margin:0;font-size:13px;line-height:18px;color:")
                        .append(MUTED)
                        .append(";\">")
                        .append(value)
                        .append("</p>\n");
            }
        }
        String preview = parts.stream()
                .filter(part -> part.kind() == Kind.PARAGRAPH)
                .map(part -> HtmlUtils.htmlEscape(part.value()))
                .findFirst()
                .orElse("");

        return """
                <!doctype html>
                <html lang="en">
                <head>
                <meta charset="utf-8">
                <meta name="viewport" content="width=device-width, initial-scale=1">
                <meta name="color-scheme" content="light">
                <title>%1$s</title>
                </head>
                <body style="margin:0;padding:0;background-color:%2$s;font-family:%3$s;">
                <div style="display:none;max-height:0;overflow:hidden;opacity:0;">%4$s</div>
                <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="background-color:%2$s;">
                <tr><td align="center" style="padding:32px 16px;">
                <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="max-width:480px;">
                <tr><td style="padding:0 4px 16px;font-family:%3$s;font-size:20px;line-height:26px;font-weight:800;letter-spacing:-0.3px;color:%5$s;">
                <span style="color:%6$s;">Gym</span>Quest
                </td></tr>
                <tr><td style="padding:24px;border:1px solid %7$s;border-radius:16px;background-color:%8$s;font-family:%3$s;">
                <h1 style="margin:0 0 12px;font-size:22px;line-height:28px;font-weight:800;letter-spacing:-0.3px;color:%5$s;">%1$s</h1>
                %9$s</td></tr>
                <tr><td style="padding:16px 4px 0;font-family:%3$s;font-size:12px;line-height:16px;color:%10$s;">
                Sent by HeroWeight because this address was entered in the app.
                </td></tr>
                </table>
                </td></tr>
                </table>
                </body>
                </html>
                """
                .formatted(
                        HtmlUtils.htmlEscape(title),
                        BACKGROUND,
                        FONT,
                        preview,
                        TEXT,
                        PRIMARY,
                        BORDER,
                        CARD,
                        body,
                        MUTED);
    }
}
