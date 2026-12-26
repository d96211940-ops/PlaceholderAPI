package ru.mot.papi;

import java.util.function.BiFunction;
import java.util.regex.*;

final class Parser {
    private static final Pattern TOKEN = Pattern.compile("%([a-zA-Z][a-zA-Z0-9]{0,31})_([a-zA-Z0-9_.:-]{1,128})%");
    static String parse(String text, BiFunction<String,String,String> resolver) {
        if (text == null || text.length() > 32768 || text.indexOf('%') < 0) return text;
        Matcher m = TOKEN.matcher(text);
        StringBuilder out = new StringBuilder(text.length());
        int end = 0, count = 0;
        while (count++ < 256 && m.find()) {
            String value = resolver.apply(m.group(1).toLowerCase(java.util.Locale.ROOT), m.group(2));
            if (value == null || value.length() > 4096) continue;
            out.append(text, end, m.start()).append(value);
            end = m.end();
            if (out.length() > 65536) return text;
        }
        if (end == 0 || out.length() + text.length() - end > 65536) return text;
        return out.append(text, end, text.length()).toString();
    }
}
