package com.heroweight.platform;

/**
 * Sends an email. A module writes the words as an {@link EmailContent}; how the email looks, who it
 * is from and where it goes out are decided here and in configuration.
 */
public interface Mailer {

    void send(String to, String subject, EmailContent content);
}
