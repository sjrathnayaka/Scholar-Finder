package com.scholarfinder.notification.support;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.parser.Parser;
import org.jsoup.safety.Safelist;

import java.util.Arrays;
import java.util.Locale;

/**
 * R3 / ISP-03: text that other people will read is stored as plain text. HTML tags are removed
 * before saving, so a script typed into a form can never run in another user's browser
 * (stored XSS). Links are limited to http and https, which blocks javascript: links.
 */
public final class TextSanitizer {

    private static final Document.OutputSettings OUTPUT = new Document.OutputSettings().prettyPrint(false);

    private TextSanitizer() {
    }

    /** Removes any HTML tags and keeps the readable text, including line breaks. */
    public static String plain(String input) {
        if (input == null) {
            return null;
        }
        String value = input;
        for (int i = 0; i < 3 && value.indexOf('<') >= 0; i++) {
            String next = Parser.unescapeEntities(Jsoup.clean(value, "", Safelist.none(), OUTPUT), false);
            if (next.equals(value)) {
                return value; // nothing to remove: a "<" here is ordinary text such as "3.5 < 4.0"
            }
            value = next;
        }
        if (value.indexOf('<') >= 0
                && !Parser.unescapeEntities(Jsoup.clean(value, "", Safelist.none(), OUTPUT), false).equals(value)) {
            value = value.replace("<", "").replace(">", "");
        }
        return value;
    }

    /** Cleans every value of a list field. */
    public static String[] plain(String[] values) {
        if (values == null) {
            return null;
        }
        return Arrays.stream(values).map(TextSanitizer::plain).toArray(String[]::new);
    }

    /**
     * Accepts an empty value, an http(s) link, a site-relative path or an embedded image
     * (data:image/...;base64). Anything else, such as a javascript: link, is refused.
     */
    public static String url(String input) {
        if (input == null || input.isBlank()) {
            return input;
        }
        String value = input.trim();
        String lower = value.toLowerCase(Locale.ROOT);
        if (lower.startsWith("https://") || lower.startsWith("http://")
                || (value.startsWith("/") && !value.startsWith("//"))
                || lower.matches("^data:image/(png|jpe?g|gif|webp);base64,[a-z0-9+/=\\s]*$")) {
            return value;
        }
        throw new IllegalArgumentException("Links must start with http:// or https://");
    }
}
