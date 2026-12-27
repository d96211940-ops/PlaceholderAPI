package ru.mot.papi;

import java.util.*;
import java.util.function.BiFunction;
import java.util.regex.*;

final class Parser {
  private static final String SIMPLE = "[A-Za-z0-9_.:-]{1,128}";
  private static final Pattern TOKEN =
      Pattern.compile(
          "%([a-zA-Z][a-zA-Z0-9]{0,31})_(" + SIMPLE + "|[0-9{}A-Za-z_+*/(),.: ^-]{1,256})%");
  private static final Pattern BRACKET =
      Pattern.compile("\\{([A-Za-z][A-Za-z0-9]{0,31})_(" + SIMPLE + ")\\}");

  record Part(int start, int end, String id, String args) {}

  record Plan(String text, List<Part> parts) {
    String render(BiFunction<String, String, String> resolver) {
      if (parts.isEmpty()) return text;
      StringBuilder out = new StringBuilder(text.length());
      int end = 0;
      for (Part m : parts) {
        String v = resolver.apply(m.id, m.args);
        if (v == null || v.length() > 4096) continue;
        out.append(text, end, m.start).append(v);
        end = m.end;
        if (out.length() > 65536) return text;
      }
      return end == 0 || out.length() + text.length() - end > 65536
          ? text
          : out.append(text, end, text.length()).toString();
    }
  }

  static Plan compile(String text, boolean brackets) {
    if (text == null || text.length() > 32768 || text.indexOf(brackets ? '{' : '%') < 0)
      return new Plan(text, List.of());
    Matcher m = (brackets ? BRACKET : TOKEN).matcher(text);
    List<Part> parts = new ArrayList<>();
    while (parts.size() < 256 && m.find()) {
      String id = m.group(1).toLowerCase(Locale.ROOT);
      if (!id.equals("math") && !m.group(2).matches(SIMPLE)) continue;
      parts.add(new Part(m.start(), m.end(), id, m.group(2)));
    }
    return new Plan(text, List.copyOf(parts));
  }

  static String parse(String text, BiFunction<String, String, String> resolver) {
    return compile(text, false).render(resolver);
  }
}
