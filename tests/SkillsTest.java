package ru.mot.papi;

import java.nio.file.*;
import java.util.*;

public class SkillsTest {
  public static void main(String[] args) throws Exception {
    assert Skills.duration(90061, "").equals("1 д 1 ч 1 мин 1 с");
    assert Skills.duration(90061, "_clock").equals("25:01:01");
    assert Skills.duration(90061, "_minutes").equals("1501");
    assert Skills.duration(0, "_short").equals("0м 0с");
    Skills.Profile p = new Skills.Profile();
    p.join("One");
    p.join("One");
    p.kill();
    p.kill();
    p.die(false);
    p.kill();
    p.die(true);
    assert p.value("kd").equals("1.50");
    assert p.value("best_streak").equals("2");
    assert p.value("streak").equals("0");
    assert p.value("pvp_deaths").equals("1");
    p.start -= 90_061_000_000_000L;
    p.leave();
    p.leave();
    assert p.value("playtime_hours").equals("25");
    assert p.value("session_seconds").equals("0");
    assert p.value("joins").equals("1");
    assert Formula.eval("max(5,2^3)+2*3").equals("14");
    assert Formula.eval("1/0") == null;
    assert Formula.eval("(".repeat(50) + "2" + ")".repeat(50)) == null;
    byte[] bytes = Files.readAllBytes(Path.of("dist/PlaceholderAPI-2.0.0.jar"));
    Cloud.validate(
        bytes,
        HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(bytes)));
    try {
      Cloud.validate(bytes, "0".repeat(64));
      throw new AssertionError();
    } catch (java.io.IOException ok) {
    }
    System.out.println("PASS: Skills, math, digest");
  }
}
