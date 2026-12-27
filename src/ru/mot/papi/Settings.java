package ru.mot.papi;

import java.io.*;
import java.nio.file.*;
import java.util.*;

final class Settings {
  final Properties constants, config, messages;
  final Map<String, Integer> ttl = new HashMap<>();
  final Map<String, String[]> animations = new HashMap<>(), conditions = new HashMap<>();
  final int interval;
  final Cloud cloud;

  static Properties read(Path path) throws IOException {
    Properties p = new Properties();
    try (var reader = Files.newBufferedReader(path)) {
      p.load(reader);
    }
    return p;
  }

  Settings(Path dir) throws IOException {
    cloud = new Cloud(dir);
    constants = read(dir.resolve("constants.properties"));
    messages = read(dir.resolve("messages.properties"));
    config = read(dir.resolve("config.properties"));
    for (String k : constants.stringPropertyNames())
      if (!k.matches("[a-zA-Z0-9_.:-]{1,128}") || constants.getProperty(k).length() > 4096)
        throw new IOException(k);
    interval = Integer.parseInt(config.getProperty("save-ticks", "1200"));
    if (interval < 20) throw new IOException("save-ticks");
    for (String k : config.stringPropertyNames()) {
      String v = config.getProperty(k);
      String[] a = v.split("\\|", -1);
      if (k.startsWith("cache."))
        ttl.put(k.substring(6), Math.clamp(Integer.parseInt(v), 0, 72000));
      if (k.startsWith("animation.")) {
        if (a.length < 2 || Integer.parseInt(a[0]) < 1) throw new IOException(k);
        animations.put(k.substring(10), a);
      }
      if (k.startsWith("condition.")) {
        if (a.length != 5 || !Set.of(">", "<", "<=", ">=", "==", "!=").contains(a[1]))
          throw new IOException(k);
        Double.parseDouble(a[2]);
        conditions.put(k.substring(10), a);
      }
    }
  }

  String animation(String key, int tick) {
    String[] a = animations.get(key);
    return a == null ? null : a[1 + Math.floorMod(tick / Integer.parseInt(a[0]), a.length - 1)];
  }

  String condition(String key, java.util.function.Function<String, String> resolver) {
    String[] a = conditions.get(key);
    if (a == null) return null;
    try {
      double x = Double.parseDouble(resolver.apply(a[0])), y = Double.parseDouble(a[2]);
      return (switch (a[1]) {
            case ">" -> x > y;
            case "<" -> x < y;
            case ">=" -> x >= y;
            case "<=" -> x <= y;
            case "==" -> x == y;
            default -> x != y;
          })
          ? a[3]
          : a[4];
    } catch (NumberFormatException | NullPointerException ex) {
      return null;
    }
  }
}
