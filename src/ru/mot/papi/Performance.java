package ru.mot.papi;

import cn.nukkit.event.*;
import cn.nukkit.event.server.ServerTickEndEvent;
import java.util.*;

public final class Performance implements Listener {
  private final long[] sample = new long[200];
  private int index;
  private double p95, p99;
  private boolean ready;

  @EventHandler
  public void end(ServerTickEndEvent e) {
    sample[index++] = e.getDurationNanos();
    if (index == sample.length) {
      index = 0;
      long[] sorted = sample.clone();
      Arrays.sort(sorted);
      p95 = sorted[189] / 1e6;
      p99 = sorted[197] / 1e6;
      ready = true;
    }
  }

  String percentile(boolean high) {
    return ready ? String.format(Locale.ROOT, "%.2f", high ? p99 : p95) : null;
  }
}
