package ru.mot.papi;

import java.math.*;

final class Formula {
  private final String s;
  private int pos;

  private Formula(String input) {
    s = input.replace(" ", "");
  }

  static String eval(String s) {
    if (s.length() > 256) return null;
    try {
      Formula f = new Formula(s);
      double result = f.expression(0);
      if (f.pos != f.s.length() || !Double.isFinite(result)) return null;
      return BigDecimal.valueOf(result)
          .setScale(6, RoundingMode.HALF_UP)
          .stripTrailingZeros()
          .toPlainString();
    } catch (IllegalArgumentException ex) {
      return null;
    }
  }

  boolean take(char c) {
    if (pos < s.length() && s.charAt(pos) == c) {
      pos++;
      return true;
    }
    return false;
  }

  double expression(int depth) {
    if (depth > 24) throw new IllegalArgumentException();
    double v = term(depth);
    while (true) {
      if (take('+')) v += term(depth);
      else if (take('-')) v -= term(depth);
      else return v;
    }
  }

  double term(int d) {
    double v = factor(d);
    while (true) {
      if (take('*')) v *= factor(d);
      else if (take('/')) v /= factor(d);
      else return v;
    }
  }

  double factor(int d) {
    if (d > 24) throw new IllegalArgumentException();
    if (take('-')) return -factor(d + 1);
    int start = pos;
    double v;
    while (pos < s.length() && Character.isLetter(s.charAt(pos))) pos++;
    String name = s.substring(start, pos);
    if (take('(')) {
      double a = expression(d + 1);
      boolean binary = name.equals("min") || name.equals("max");
      if (binary && !take(',')) throw new IllegalArgumentException();
      double b = binary ? expression(d + 1) : 0;
      if (!take(')')) throw new IllegalArgumentException();
      v =
          switch (name) {
            case "" -> a;
            case "round" -> Math.floor(a + 0.5);
            case "sqrt" -> Math.sqrt(a);
            case "floor" -> Math.floor(a);
            case "ceil" -> Math.ceil(a);
            case "min" -> Math.min(a, b);
            case "max" -> Math.max(a, b);
            default -> throw new IllegalArgumentException();
          };
    } else {
      while (pos < s.length() && "0123456789.".indexOf(s.charAt(pos)) >= 0) pos++;
      v = Double.parseDouble(s.substring(start, pos));
    }
    return take('^') ? Math.pow(v, factor(d + 1)) : v;
  }
}
