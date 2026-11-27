package com.gymquest.platform.mail;

import com.gymquest.platform.GymQuestProperties;
import com.gymquest.platform.Mailer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

@Configuration
class MailConfig {

    private static final Logger log = LoggerFactory.getLogger(MailConfig.class);

    /**
     * Mail goes out over SMTP when a server is configured (spring.mail.host). Without one nothing is
     * sent: the attempt is logged without the message text, because that text holds sign-in codes.
     */
    @Bean
    Mailer mailer(ObjectProvider<JavaMailSender> sender, GymQuestProperties properties) {
        JavaMailSender smtp = sender.getIfAvailable();
        if (smtp == null) {
            log.warn("no mail server configured (spring.mail.host); emails will not be sent");
            return (to, subject, text) -> log.atWarn()
                    .addKeyValue("subject", subject)
                    .log("email not sent: no mail server configured");
        }
        String from = properties.mail().from();
        return (to, subject, text) -> {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(from);
            message.setTo(to);
            message.setSubject(subject);
            message.setText(text);
            smtp.send(message);
            log.atInfo().addKeyValue("subject", subject).log("email sent");
        };
    }
}
