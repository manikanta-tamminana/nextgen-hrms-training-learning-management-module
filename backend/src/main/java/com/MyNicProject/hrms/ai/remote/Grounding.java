package com.MyNicProject.hrms.ai.remote;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Cheap checks that model-written text stays with the supplied facts. They catch
 * invented figures and links. They cannot show that a sentence is sensible, which
 * is why results are labelled and can be reviewed.
 */
public final class Grounding {

    private static final Pattern NUMBER = Pattern.compile("\\d+(?:\\.\\d+)?");
    private static final Pattern LINK = Pattern.compile("(?i)https?://|www\\.");

    private final Set<BigDecimal> allowed;

    private Grounding(Set<BigDecimal> allowed) {
        this.allowed = allowed;
    }

    /** @param suppliedText everything that was sent to the model */
    public static Grounding in(String suppliedText) {
        Set<BigDecimal> numbers = new HashSet<>();
        var matcher = NUMBER.matcher(suppliedText);
        while (matcher.find()) {
            numbers.add(normalise(matcher.group()));
        }
        return new Grounding(numbers);
    }

    /** True when the text is present, not too long, has no link and every number in it was supplied. */
    public boolean accepts(String text, int maximumLength) {
        if (text == null || text.isBlank() || text.length() > maximumLength || LINK.matcher(text).find()) {
            return false;
        }
        var matcher = NUMBER.matcher(text);
        while (matcher.find()) {
            if (!allowed.contains(normalise(matcher.group()))) {
                return false;
            }
        }
        return true;
    }

    private static BigDecimal normalise(String number) {
        return new BigDecimal(number).stripTrailingZeros();
    }
}
