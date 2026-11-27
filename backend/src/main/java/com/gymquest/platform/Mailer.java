package com.gymquest.platform;

/** Sends a plain-text email. Modules write the words; where the mail goes out is configuration. */
public interface Mailer {

    void send(String to, String subject, String text);
}
