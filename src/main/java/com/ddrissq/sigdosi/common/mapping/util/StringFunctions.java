package com.ddrissq.sigdosi.common.mapping.util;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.mapstruct.Named;
import org.owasp.html.HtmlPolicyBuilder;
import org.owasp.html.PolicyFactory;
import org.owasp.html.Sanitizers;
import org.springframework.util.StringUtils;

import java.util.Arrays;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class StringFunctions {

    private static final Pattern ALLOWED_CSS_CLASSES_PATTERN = Pattern.compile(
            "^(text-center|text-left|text-right|text-justify)$");
    private static final PolicyFactory PLAIN_TEXT = new HtmlPolicyBuilder()
            .toFactory();
    private static final PolicyFactory ATTRIBUTES = new HtmlPolicyBuilder()
            .allowAttributes("class")
            .matching(ALLOWED_CSS_CLASSES_PATTERN)
            .globally()
            .allowElements("ol")
            .allowAttributes("start")
            .matching(Pattern.compile("-?[0-9]+"))
            .onElements("ol")
            .toFactory();
    private static final PolicyFactory ADDITIONAL_BLOCKS = new HtmlPolicyBuilder()
            .allowElements("hr")
            .toFactory();
    private static final PolicyFactory LINKS = new HtmlPolicyBuilder()
            .allowElements("a")
            .allowUrlProtocols("http", "https", "mailto", "tel")
            .allowAttributes("href")
            .onElements("a")
            .allowAttributes("target")
            .matching(Pattern.compile("_blank"))
            .onElements("a")
            .requireRelsOnLinks("nofollow", "noopener", "noreferrer")
            .toFactory();
    private static final PolicyFactory FORMATTING_BLOCKS_AND_LINKS = Sanitizers.FORMATTING
            .and(Sanitizers.BLOCKS)
            .and(ADDITIONAL_BLOCKS)
            .and(LINKS)
            .and(ATTRIBUTES);

    @Named(value = "toUpperCase")
    public static String toUpperCase(String value) {
        return !StringUtils.hasText(value)
                ? value
                : value.trim().toUpperCase();
    }

    @Named(value = "toLowerCase")
    public static String toLowerCase(String value) {
        return !StringUtils.hasText(value)
                ? value
                : value.trim().toLowerCase();
    }

    @Named(value = "capitalize")
    public static String capitalize(String value) {
        if (!StringUtils.hasText(value)) {
            return value;
        }
        return Arrays.stream(value.trim().toLowerCase().split("\\s+"))
                .map(StringUtils::capitalize)
                .collect(Collectors.joining(" "));
    }

    @Named(value = "sanitizePlainText")
    public static String sanitizePlainText(String value) {
        return sanitize(value, PLAIN_TEXT);
    }

    @Named(value = "sanitizeFormattingBlocksAndLinks")
    public static String sanitizeFormattingBlocksAndLinks(String value) {
        return sanitize(value, FORMATTING_BLOCKS_AND_LINKS);
    }

    private static String sanitize(String value, PolicyFactory policy) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        String sanitized = policy.sanitize(value);
        return StringUtils.hasText(sanitized) ? sanitized : null;
    }

}
