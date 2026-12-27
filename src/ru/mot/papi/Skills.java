package ru.mot.papi;

import cn.nukkit.Player;
import cn.nukkit.event.*;
import cn.nukkit.event.block.*;
import cn.nukkit.event.entity.*;
import cn.nukkit.event.player.*;
import java.io.*;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;

public final class Skills implements Listener {
  static final List<String> FIELDS =
      List.of(
          "kills",
          "deaths",
          "mob_kills",
          "streak",
          "best_streak",
          "joins",
          "blocks_broken",
          "blocks_placed",
          "play_ms",
          "first_join",
          "last_join",
          "last_seen",
          "pvp_deaths",
          "longest_session_ms");

  static final class Profile {
    long[] n = new long[FIELDS.size()];
    String name = "";
    long start;
    boolean online;

    long elapsed(long now) {
      return online ? Math.max(0, (now - start) / 1_000_000) : 0;
    }

    long[] snapshot(long now) {
      long[] a = n.clone();
      a[8] += elapsed(now);
      a[13] = Math.max(a[13], elapsed(now));
      if (online) a[11] = System.currentTimeMillis();
      return a;
    }

    void join(String nick) {
      if (online) return;
      online = true;
      name = nick;
      start = System.nanoTime();
      n[5]++;
      n[10] = System.currentTimeMillis();
      if (n[9] == 0) n[9] = n[10];
    }

    void leave() {
      if (online) {
        n = snapshot(System.nanoTime());
        online = false;
      }
    }

    void kill() {
      n[0]++;
      n[4] = Math.max(n[4], ++n[3]);
    }

    void die(boolean pvp) {
      n[1]++;
      n[3] = 0;
      if (pvp) n[12]++;
    }

    String value(String k) {
      long now = System.nanoTime();
      long[] a = snapshot(now);
      int i = FIELDS.indexOf(k);
      if (i >= 0) return "" + a[i];
      if (k.startsWith("playtime")) return duration(a[8] / 1000, k.substring(8));
      if (k.startsWith("session")) return duration(elapsed(now) / 1000, k.substring(7));
      return switch (k) {
        case "name" -> name;
        case "online" -> "" + online;
        case "kd", "kdr" -> String.format(Locale.ROOT, "%.2f", (double) a[0] / Math.max(1, a[1]));
        case "killstreak" -> "" + a[3];
        case "best_killstreak" -> "" + a[4];
        case "total_kills" -> "" + (a[0] + a[2]);
        case "longest_session" -> duration(a[13] / 1000, "");
        case "average_session" -> duration(a[8] / Math.max(1, a[5]) / 1000, "");
        case "first_join_date", "last_join_date", "last_seen_date" ->
            Instant.ofEpochMilli(
                    a[k.startsWith("first") ? 9 : k.equals("last_join_date") ? 10 : 11])
                .atZone(ZoneId.systemDefault())
                .toLocalDate()
                .toString();
        default -> null;
      };
    }
  }

  static String duration(long seconds, String suffix) {
    long m = seconds / 60, h = m / 60, d = h / 24;
    return switch (suffix) {
      case "_seconds" -> "" + seconds;
      case "_minutes" -> "" + m;
      case "_hours" -> "" + h;
      case "_days" -> "" + d;
      case "_clock", "_hms" ->
          String.format(Locale.ROOT, "%02d:%02d:%02d", h, m % 60, seconds % 60);
      case "_short" ->
          d > 0
              ? d + "д " + h % 24 + "ч"
              : h > 0 ? h + "ч " + m % 60 + "м" : m + "м " + seconds % 60 + "с";
      case "", "_formatted" ->
          (d > 0 ? d + " д " : "") + h % 24 + " ч " + m % 60 + " мин " + seconds % 60 + " с";
      default -> null;
    };
  }

  private final Map<UUID, Profile> data = new HashMap<>();
  private final ExecutorService io =
      Executors.newSingleThreadExecutor(Thread.ofPlatform().name("papi-save").factory());
  private Future<?> pending;
  private final Path file;
  private final PlaceholderAPI api;

  Skills(PlaceholderAPI plugin) throws IOException {
    api = plugin;
    file = plugin.getDataFolder().toPath().resolve("skills.properties");
    if (Files.exists(file)) {
      Properties props = new Properties();
      try (var in = Files.newBufferedReader(file)) {
        props.load(in);
      }
      for (String id : props.stringPropertyNames()) {
        String[] fields = props.getProperty(id).split(",", FIELDS.size() + 1);
        if (fields.length != FIELDS.size() + 1) throw new IOException("Invalid skills data");
        Profile p = new Profile();
        for (int i = 0; i < p.n.length; i++) p.n[i] = Long.parseLong(fields[i]);
        p.name = fields[p.n.length];
        data.put(UUID.fromString(id), p);
      }
    }
    for (Player p : plugin.getServer().getOnlinePlayers().values()) enter(p);
  }

  private Profile enter(Player p) {
    Profile s = data.computeIfAbsent(p.getUniqueId(), id -> new Profile());
    s.join(p.getName());
    return s;
  }

  String get(UUID id, String key) {
    Profile p = data.get(id);
    return p == null ? null : p.value(key.toLowerCase(Locale.ROOT));
  }

  UUID find(String query) {
    try {
      return UUID.fromString(query);
    } catch (IllegalArgumentException ignored) {
    }
    return data.entrySet().stream()
        .filter(e -> e.getValue().name.equalsIgnoreCase(query))
        .max(Comparator.comparingLong(e -> e.getValue().n[10]))
        .map(Map.Entry::getKey)
        .orElse(null);
  }

  @EventHandler(priority = EventPriority.LOWEST)
  public void join(PlayerJoinEvent e) {
    enter(e.getPlayer());
  }

  @EventHandler(priority = EventPriority.MONITOR)
  public void quit(PlayerQuitEvent e) {
    Profile s = data.get(e.getPlayer().getUniqueId());
    if (s != null) s.leave();
    api.clearCache();
  }

  private Player killer(EntityDeathEvent e) {
    if (e.getEntity().getLastDamageCause() instanceof EntityDamageByEntityEvent hit
        && hit.getDamager() instanceof Player p
        && p != e.getEntity()
        && p.isOnline()) return p;
    return null;
  }

  @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
  public void death(PlayerDeathEvent e) {
    Player p = killer(e);
    enter(e.getEntity()).die(p != null);
    if (p != null) enter(p).kill();
  }

  @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
  public void mob(EntityDeathEvent e) {
    if (e.getEntity() instanceof Player) return;
    Player p = killer(e);
    if (p != null) enter(p).n[2]++;
  }

  @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
  public void place(BlockPlaceEvent e) {
    if (e.getPlayer() != null) enter(e.getPlayer()).n[7]++;
  }

  @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
  public void broken(BlockBreakEvent e) {
    if (e.getPlayer() != null) enter(e.getPlayer()).n[6]++;
  }

  void save(boolean closing) {
    if (!closing && pending != null && !pending.isDone()) return;
    record Snapshot(String name, long[] values) {}
    Map<UUID, Snapshot> snapshot = new HashMap<>();
    long now = System.nanoTime();
    data.forEach((id, p) -> snapshot.put(id, new Snapshot(p.name, p.snapshot(now))));
    pending =
        io.submit(
            () -> {
              Properties props = new Properties();
              snapshot.forEach(
                  (id, p) -> {
                    StringBuilder v = new StringBuilder();
                    for (long n : p.values()) v.append(n).append(',');
                    props.setProperty(id.toString(), v.append(p.name).toString());
                  });
              try {
                Path tmp = file.resolveSibling("skills.tmp");
                try (var out = Files.newBufferedWriter(tmp)) {
                  props.store(out, "MOT Skills v1");
                }
                try {
                  Files.move(
                      tmp,
                      file,
                      StandardCopyOption.ATOMIC_MOVE,
                      StandardCopyOption.REPLACE_EXISTING);
                } catch (AtomicMoveNotSupportedException ex) {
                  Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
                }
              } catch (IOException ex) {
                api.getLogger().error("Skills: " + ex);
              }
            });
    if (closing) {
      io.shutdown();
      try {
        pending.get();
      } catch (InterruptedException ex) {
        Thread.currentThread().interrupt();
      } catch (ExecutionException ex) {
        api.getLogger().error(ex.toString());
      }
    }
  }
}
