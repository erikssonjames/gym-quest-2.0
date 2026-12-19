package com.heroweight.platform;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class EmailContentTests {

    private final EmailContent content = EmailContent.titled("Your sign-up code")
            .paragraph("Enter this code in the HeroWeight app to finish creating your account.")
            .code("339492")
            .paragraph("The code works for 30 minutes.")
            .finePrint("If you did not ask for this, you can ignore this email.");

    @Test
    void thePlainTextFormSaysEverythingInOrder() {
        assertThat(content.text())
                .isEqualTo("""
                        Your sign-up code

                        Enter this code in the HeroWeight app to finish creating your account.

                        339492

                        The code works for 30 minutes.

                        If you did not ask for this, you can ignore this email.

                        HeroWeight
                        """);
    }

    @Test
    void theHtmlFormCarriesTheSameWords() {
        String html = content.html();

        assertThat(html)
                .startsWith("<!doctype html>")
                .contains("<h1 ", ">Your sign-up code</h1>")
                .contains(">339492</p>")
                .contains("The code works for 30 minutes.")
                .contains("If you did not ask for this, you can ignore this email.");
        // The first paragraph doubles as the preview line that inboxes show next to the subject.
        assertThat(html.indexOf("Enter this code")).isLessThan(html.indexOf("<table"));
    }

    @Test
    void whatAModulePassesInCannotInjectMarkup() {
        String html = EmailContent.titled("Hello <b>you</b>")
                .paragraph("<script>alert(1)</script> & more")
                .html();

        assertThat(html)
                .doesNotContain("<script>")
                .doesNotContain("<b>you</b>")
                .contains("&lt;script&gt;alert(1)&lt;/script&gt; &amp; more");
    }
}
