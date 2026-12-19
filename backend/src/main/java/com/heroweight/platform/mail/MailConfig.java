package com.heroweight.platform.mail;

import com.heroweight.platform.HeroWeightProperties;
import com.heroweight.platform.Mailer;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import java.nio.charset.StandardCharsets;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;

@Configuration
class MailConfig {

    private static final Logger log = LoggerFactory.getLogger(MailConfig.class);

    /**
     * Mail goes out over SMTP when a server is configured (spring.mail.host). Without one nothing is
     * sent: the attempt is logged without the message text, because that text holds sign-in codes.
     *
     * <p>Every email carries an HTML part and a plain-text part with the same words, and a sender
     * that a person can answer. Mail that looks like a machine talking to nobody is what ends up in spam.
     */
    @Bean
    Mailer mailer(ObjectProvider<JavaMailSender> sender, HeroWeightProperties properties) {
        JavaMailSender smtp = sender.getIfAvailable();
        if (smtp == null) {
            log.warn("no mail server configured (spring.mail.host); emails will not be sent");
            return (to, subject, content) -> log.atWarn()
                    .addKeyValue("subject", subject)
                    .log("email not sent: no mail server configured");
        }
        String from = properties.mail().from();
        String replyTo = properties.mail().replyTo();
        return (to, subject, content) -> {
            MimeMessage message = smtp.createMimeMessage();
            try {
                MimeMessageHelper helper = new MimeMessageHelper(message, true, StandardCharsets.UTF_8.name());
                helper.setFrom(from);
                if (replyTo != null && !replyTo.isBlank()) {
                    helper.setReplyTo(replyTo);
                }
                helper.setTo(to);
                helper.setSubject(subject);
                helper.setText(content.text(), content.html());
            } catch (MessagingException e) {
                throw new IllegalStateException("could not build the email \"" + subject + "\"", e);
            }
            smtp.send(message);
            log.atInfo().addKeyValue("subject", subject).log("email sent");
        };
    }
}
