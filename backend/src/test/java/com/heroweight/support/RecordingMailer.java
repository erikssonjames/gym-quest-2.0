package com.heroweight.support;

import com.heroweight.platform.EmailContent;
import com.heroweight.platform.Mailer;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Stands in for the mail server in tests and keeps what was "sent", so a test can read the code from an email. */
public class RecordingMailer implements Mailer {

    /** One sent email, in both of its forms. */
    public record Mail(String to, String subject, String text, String html) {}

    private static final Pattern CODE = Pattern.compile("\\b(\\d{6})\\b");

    private final List<Mail> sent = new CopyOnWriteArrayList<>();

    @Override
    public void send(String to, String subject, EmailContent content) {
        sent.add(new Mail(to, subject, content.text(), content.html()));
    }

    public List<Mail> sentTo(String to) {
        return sent.stream().filter(mail -> mail.to().equals(to)).toList();
    }

    /**
     * The newest email to an address whose subject contains {@code subjectPart}. Mail goes out just after
     * the request that caused it has been answered, so this waits a moment for it.
     */
    public Mail await(String to, String subjectPart) {
        Instant deadline = Instant.now().plus(Duration.ofSeconds(5));
        while (Instant.now().isBefore(deadline)) {
            List<Mail> matching = sentTo(to).stream()
                    .filter(mail -> mail.subject().contains(subjectPart))
                    .toList();
            if (!matching.isEmpty()) {
                return matching.getLast();
            }
            try {
                Thread.sleep(25);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new AssertionError(e);
            }
        }
        throw new AssertionError("no email about \"" + subjectPart + "\" to " + to + "; got " + sentTo(to));
    }

    /** The six-digit code from the newest email to an address whose subject contains {@code subjectPart}. */
    public String awaitCode(String to, String subjectPart) {
        Mail mail = await(to, subjectPart);
        Matcher matcher = CODE.matcher(mail.text());
        if (!matcher.find()) {
            throw new AssertionError("no code in the email: " + mail);
        }
        return matcher.group(1);
    }
}
