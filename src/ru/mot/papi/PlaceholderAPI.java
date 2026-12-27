package ru.mot.papi;

import cn.nukkit.Player;
import cn.nukkit.TickSample;
import cn.nukkit.command.*;
import cn.nukkit.command.data.*;
import cn.nukkit.event.*;
import cn.nukkit.event.plugin.PluginDisableEvent;
import cn.nukkit.plugin.*;
import java.nio.file.Files;
import java.util.*;

public final class PlaceholderAPI extends PluginBase implements Listener {
  @FunctionalInterface
  public interface Expansion {
    String resolve(Player player, String parameter);
  }

  private record Entry(Plugin owner, Expansion handler) {}

  private final Map<String, Entry> registry = new TreeMap<>();
  private static volatile PlaceholderAPI instance;
  private Settings settings;
  private Skills skills;
  private final Performance perf = new Performance();
  private ExpansionManager manager;
  private final Set<String> resolving = new HashSet<>();
  private final Map<String, long[]> timings = new TreeMap<>();
  private final Map<String, List<String>> catalog = new TreeMap<>();

  private record Cached(int tick, String value) {}

  private final Map<String, Cached> cache = new HashMap<>();
  private long hits;
  private int remaining;
  private int saveTicks;
  private final java.util.concurrent.atomic.AtomicBoolean downloading =
      new java.util.concurrent.atomic.AtomicBoolean();

  private void cloud(CommandSender who, String[] a) {
    if (!allowed(who, "admin")) return;
    Cloud cloud = settings.cloud;
    if (a.length < 2 || a[1].equals("list")) {
      who.sendMessage(cloud.list());
      return;
    }
    if (a.length == 3 && a[1].equals("info")) {
      who.sendMessage(cloud.info(a[2]));
      return;
    }
    if (!(who instanceof ConsoleCommandSender)
        || a.length != 4
        || !a[1].equals("download")
        || !a[3].equals("confirm")
        || !cloud.has(a[2])) {
      who.sendMessage("Консоль: papi cloud download <ID> confirm");
      return;
    }
    if (!downloading.compareAndSet(false, true)) {
      who.sendMessage("Загрузка уже идёт");
      return;
    }
    String id = a[2];
    who.sendMessage("Загрузка " + id);
    Thread.ofPlatform()
        .daemon()
        .name("papi-cloud")
        .start(
            () -> {
              try {
                cloud.download(id);
                getLogger().info(id + ".jar проверен и помещён в downloads");
              } catch (Exception e) {
                getLogger().warning("Cloud: " + e.getClass().getSimpleName());
              } finally {
                downloading.set(false);
              }
            });
  }

  private static String key(String id) {
    return id.toLowerCase(Locale.ROOT);
  }

  public static PlaceholderAPI getInstance() {
    return Objects.requireNonNull(instance, "PlaceholderAPI offline");
  }

  @Override
  public void onEnable() {
    try {
      for (String file :
          List.of(
              "constants.properties",
              "config.properties",
              "messages.properties",
              "cloud.properties")) saveResource(file, false);
      settings = new Settings(getDataFolder().toPath());
      skills = new Skills(this);
      manager = new ExpansionManager(this);
      instance = this;
      getServer().getPluginManager().registerEvents(this, this);
      getServer().getPluginManager().registerEvents(skills, this);
      getServer().getPluginManager().registerEvents(perf, this);
      register(this, "custom", (p, k) -> settings.constants.getProperty(k));
      for (String id : List.of("player", "world", "mot", "server", "inventory", "bedrock"))
        register(this, id, (p, k) -> builtin(p, id + "_" + key(k)));
      for (String id : List.of("skills", "skils"))
        register(this, id, (p, k) -> p == null ? null : skills.get(p.getUniqueId(), k));
      register(this, "math", (p, k) -> Formula.eval(setBracketPlaceholders(p, k)));
      register(this, "animation", (p, k) -> settings.animation(k, getServer().getTick()));
      register(
          this,
          "condition",
          (p, k) -> settings.condition(k, id -> setPlaceholders(p, "%" + id + "%")));
      register(this, "rel", (p, k) -> null);
      try (var in = getResource("keys.txt")) {
        for (String s :
            new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).split("\\s+"))
          catalog.computeIfAbsent(s.split("_", 2)[0], i -> new ArrayList<>()).add(s);
      }
      manager.loadAll();
      if (getCommand("papi") instanceof Command command) {
        var params = new LinkedHashMap<String, CommandParameter[]>();
        params.put(
            "default",
            new CommandParameter[] {
              CommandParameter.newEnum(
                  "papi_action",
                  true,
                  "help version list info placeholders search skills offline parse parserel test bcparse stats timings cache dump reload register unregister cloud"
                      .split(" ")),
              CommandParameter.newType("args", true, CommandParamType.RAWTEXT)
            });
        command.setCommandParameters(params);
      }
      getServer()
          .getScheduler()
          .scheduleRepeatingTask(
              this,
              () -> {
                saveTicks += 20;
                if (saveTicks >= settings.interval) {
                  saveTicks = 0;
                  skills.save(false);
                }
              },
              20);
    } catch (Exception e) {
      getLogger().error("Ошибка запуска PlaceholderAPI: " + e);
      getServer().getPluginManager().disablePlugin(this);
    }
  }

  @Override
  public void onDisable() {
    if (manager != null) manager.close();
    if (skills != null) skills.save(true);
    registry.clear();
    cache.clear();
    instance = null;
  }

  @EventHandler
  public void disabled(PluginDisableEvent e) {
    if (e.getPlugin() == this) return;
    manager.dependencyDisabled(e.getPlugin().getName());
    for (String id : identifiers())
      if (registry.containsKey(id) && registry.get(id).owner() == e.getPlugin()) drop(id);
  }

  void check() {
    if (!getServer().isPrimaryThread() || !isEnabled())
      throw new IllegalStateException("Use main thread with enabled plugin");
  }

  public boolean register(Plugin owner, String id, Expansion handler) {
    check();
    if (!owner.isEnabled() || !id.matches("[A-Za-z][A-Za-z0-9]{0,31}"))
      throw new IllegalArgumentException(id);
    id = key(id);
    if (registry.putIfAbsent(id, new Entry(owner, Objects.requireNonNull(handler))) != null)
      return false;
    new PapiEvent(PapiEvent.Kind.REGISTER, id).call();
    return true;
  }

  void drop(String id) {
    if (registry.remove(id) != null) {
      cache.clear();
      new PapiEvent(PapiEvent.Kind.UNREGISTER, id).call();
    }
  }

  public boolean unregister(Plugin owner, String id) {
    check();
    Entry e = registry.get(key(id));
    if (e == null || owner == this || e.owner() != owner) return false;
    drop(key(id));
    return true;
  }

  public List<String> getRegisteredIdentifiers() {
    return identifiers();
  }

  public PlaceholderExpansion getExpansion(String id) {
    check();
    return manager.getExpansion(id);
  }

  public List<String> setBracketPlaceholders(Player p, List<String> lines) {
    check();
    return lines.stream().map(s -> setBracketPlaceholders(p, s)).toList();
  }

  public List<String> setRelationalPlaceholders(Player viewer, Player target, List<String> lines) {
    check();
    return lines.stream().map(s -> setRelationalPlaceholders(viewer, target, s)).toList();
  }

  public List<String> identifiers() {
    check();
    return List.copyOf(registry.keySet());
  }

  public boolean isRegistered(String id) {
    check();
    return registry.containsKey(key(id));
  }

  public ExpansionManager getExpansionManager() {
    check();
    return manager;
  }

  public String setOfflinePlaceholders(UUID id, String text) {
    check();
    return Parser.compile(text, false)
        .render(
            (prefix, k) ->
                switch (prefix) {
                  case "skills", "skils" -> skills.get(id, k);
                  case "player" ->
                      k.equals("name")
                          ? skills.get(id, "name")
                          : k.equals("uuid") ? id.toString() : null;
                  case "server", "custom", "mot" -> resolve(null, null, prefix, k);
                  default -> null;
                });
  }

  public String getSkill(UUID id, String param) {
    check();
    return skills.get(id, param);
  }

  public void clearCache() {
    check();
    cache.clear();
    new PapiEvent(PapiEvent.Kind.CACHE_CLEAR, "").call();
  }

  public List<String> getAvailablePlaceholders(String id) {
    check();
    id = key(id);
    var ext = manager.getExpansion(id);
    if (ext != null) return List.copyOf(ext.getPlaceholders());
    List<String> list = new ArrayList<>(catalog.getOrDefault(id, List.of()));
    Set<String> names =
        switch (id) {
          case "animation" -> settings.animations.keySet();
          case "condition" -> settings.conditions.keySet();
          case "custom" -> settings.constants.stringPropertyNames();
          default -> Set.of();
        };
    for (String k : names) list.add(id + "_" + k);
    return List.copyOf(list);
  }

  private String resolve(Player p, Player target, String id, String args) {
    Entry e = registry.get(id);
    if (e == null || !e.owner().isEnabled()) return null;
    String token = id + "_" + args;
    if (resolving.isEmpty()) remaining = 512;
    if (--remaining < 0 || resolving.size() >= 8 || !resolving.add(token)) return null;
    long[] stat = timings.computeIfAbsent(id, i -> new long[4]);
    long start = System.nanoTime();
    stat[0]++;
    try {
      if (id.equals("rel")) {
        if (p == null || target == null) return null;
        return switch (key(args)) {
          case "player_distance" ->
              p.getLevel() == target.getLevel() ? decimal(p.distance(target)) : null;
          case "player_same_world" -> "" + (p.getLevel() == target.getLevel());
          case "player_name" -> target.getName();
          case "player_self" -> "" + (p == target);
          default -> {
            String[] pair = args.split("_", 2);
            var ext = manager.getExpansion(pair[0]);
            yield ext == null || pair.length != 2 ? null : ext.onRelation(p, target, pair[1]);
          }
        };
      }
      int ttl = settings.ttl.getOrDefault(token, 0);
      if (ttl <= 0) return e.handler().resolve(p, args);
      String ck = (p == null ? "-" : p.getUniqueId()) + ":" + token;
      int tick = getServer().getTick();
      Cached c = cache.get(ck);
      if (c != null && tick - c.tick < ttl) {
        hits++;
        return c.value;
      }
      String v = e.handler().resolve(p, args);
      if (cache.size() >= 10000) cache.clear();
      if (v != null && v.length() <= 4096) cache.put(ck, new Cached(tick, v));
      return v;
    } catch (RuntimeException | LinkageError ex) {
      stat[2]++;
      if (System.currentTimeMillis() >= stat[3]) {
        stat[3] = System.currentTimeMillis() + 10000;
        getLogger().warning(id + ": " + ex.getClass().getSimpleName());
        new PapiEvent(PapiEvent.Kind.ERROR, id).call();
      }
      return null;
    } finally {
      stat[1] += System.nanoTime() - start;
      resolving.remove(token);
    }
  }

  public final class CompiledTemplate {
    private final Parser.Plan plan;

    private CompiledTemplate(String s) {
      plan = Parser.compile(s, false);
    }

    public String render(Player p) {
      check();
      return plan.render((id, k) -> resolve(p, null, id, k));
    }
  }

  public CompiledTemplate compile(String text) {
    return new CompiledTemplate(text);
  }

  public static boolean containsPlaceholders(String text) {
    return !Parser.compile(text, false).parts().isEmpty();
  }

  public static boolean containsBracketPlaceholders(String text) {
    return !Parser.compile(text, true).parts().isEmpty();
  }

  public String setPlaceholders(Player p, String text) {
    return compile(text).render(p);
  }

  public String setBracketPlaceholders(Player p, String text) {
    check();
    return Parser.compile(text, true).render((id, k) -> resolve(p, null, id, k));
  }

  public String setRelationalPlaceholders(Player viewer, Player target, String text) {
    check();
    return Parser.compile(text, false)
        .render((id, k) -> resolve(id.equals("rel") ? viewer : target, target, id, k));
  }

  public java.util.concurrent.CompletableFuture<String> parseAsync(UUID id, String text) {
    var result = new java.util.concurrent.CompletableFuture<String>();
    try {
      if (!isEnabled()) throw new IllegalStateException("Disabled");
      getServer()
          .getScheduler()
          .scheduleTask(
              this,
              () -> {
                try {
                  result.complete(
                      setPlaceholders(
                          id == null ? null : getServer().getPlayer(id).orElseThrow(), text));
                } catch (Exception e) {
                  result.completeExceptionally(e);
                }
              });
    } catch (Exception e) {
      result.completeExceptionally(e);
    }
    return result.orTimeout(10, java.util.concurrent.TimeUnit.SECONDS);
  }

  public List<String> setPlaceholders(Player p, List<String> lines) {
    check();
    return lines.stream().map(line -> setPlaceholders(p, line)).toList();
  }

  private static String decimal(double v) {
    return String.format(Locale.ROOT, "%.2f", v);
  }

  private String builtin(Player p, String k) {
    var s = getServer();
    TickSample t = s.getTickSample();
    Runtime rt = Runtime.getRuntime();
    Object value =
        switch (k) {
          case "mot_tick_p95" -> perf.percentile(false);
          case "mot_tick_p99" -> perf.percentile(true);
          case "mot_mspt_color" ->
              t == null ? null : t.mspt() < 40 ? "§a" : t.mspt() < 50 ? "§e" : "§c";
          case "player_playtime", "player_first_join", "player_last_join" ->
              p == null ? null : skills.get(p.getUniqueId(), k.substring(7));
          case "server_online" -> s.getOnlinePlayersCount();
          case "server_max_players" -> s.getMaxPlayers();
          case "server_motd" -> s.getMotd();
          case "server_worlds" -> s.getLevels().size();
          case "server_memory_used" -> (rt.totalMemory() - rt.freeMemory()) >> 20;
          case "server_memory_max" -> rt.maxMemory() >> 20;
          case "server_tps" -> decimal(s.getTicksPerSecond());
          case "mot_tps" -> t == null ? null : decimal(t.tps());
          case "mot_mspt" -> t == null ? null : decimal(t.mspt());
          case "mot_percent" -> t == null ? null : t.percent();
          default ->
              p == null
                  ? null
                  : switch (k) {
                    case "player_name" -> p.getName();
                    case "player_displayname" -> p.getDisplayName();
                    case "player_uuid" -> p.getUniqueId();
                    case "player_ping" -> p.getPing();
                    case "player_health" -> p.getHealth();
                    case "player_max_health" -> p.getMaxHealth();
                    case "player_food" -> p.getFoodData().getLevel();
                    case "player_level" -> p.getExperienceLevel();
                    case "player_gamemode" -> p.getGamemode();
                    case "player_x" -> p.getFloorX();
                    case "player_y" -> p.getFloorY();
                    case "player_z" -> p.getFloorZ();
                    case "player_world", "world_name" -> p.getLevel().getName();
                    case "world_online" -> p.getLevel().getPlayers().size();
                    case "world_time" -> p.getLevel().getTime();
                    case "player_radius" -> p.getViewDistance();
                    case "mot_requested_radius" -> p.getRequestedRadius();
                    case "mot_limit" -> p.getAdaptiveLimit();
                    case "mot_label" -> t == null ? null : t.label(p.getPing());
                    default -> null;
                  };
        };
    return value == null ? Extra.get(p, k) : value.toString();
  }

  private String info(String id) {
    var e = registry.get(key(id));
    var ext = manager.getExpansion(id);
    if (e == null) return "Расширение не найдено";
    return id
        + " → "
        + (ext == null
            ? e.owner().getName() + " " + e.owner().getDescription().getVersion()
            : ext.getAuthor() + " " + ext.getVersion());
  }

  private String report() {
    StringBuilder out = new StringBuilder("Cache: " + cache.size() + " hits=" + hits);
    timings.forEach(
        (k, v) ->
            out.append(
                String.format(
                    Locale.ROOT,
                    "%n%s: %d / %.4f ms avg / errors=%d",
                    k,
                    v[0],
                    v[1] / 1e6 / v[0],
                    v[2])));
    return out.toString();
  }

  private boolean allowed(CommandSender who, String node) {
    if (who.hasPermission("papi." + node)) return true;
    who.sendMessage(settings.messages.getProperty("denied", "Нет права") + " papi." + node);
    return false;
  }

  private boolean reloadSettings() {
    try {
      settings = new Settings(getDataFolder().toPath());
    } catch (Exception ex) {
      getLogger().warning(ex.toString());
      return false;
    }
    clearCache();
    new PapiEvent(PapiEvent.Kind.RELOAD, "").call();
    return true;
  }

  private Player player(CommandSender who, String name) {
    if (name.equalsIgnoreCase("me") && who instanceof Player p) return p;
    if (!allowed(who, "others")) return null;
    var p = getServer().getPlayerExact(name);
    if (p == null) who.sendMessage(settings.messages.getProperty("missing", "Игрок не найден"));
    return p;
  }

  @Override
  public boolean onCommand(CommandSender who, Command cmd, String label, String[] a) {
    if (!allowed(who, "use")) return true;
    String action = a.length == 0 ? "help" : key(a[0]);
    String arg = a.length > 1 ? a[1] : "";
    switch (action) {
      case "cloud" -> cloud(who, a);
      case "version", "info" ->
          who.sendMessage(
              arg.isEmpty() ? "PlaceholderAPI " + getDescription().getVersion() : info(arg));
      case "list" -> who.sendMessage("Расширения: " + String.join(", ", identifiers()));
      case "placeholders", "search" -> {
        List<String> found = new ArrayList<>();
        for (String id : identifiers())
          if (action.equals("search") || id.equalsIgnoreCase(arg))
            for (String k : getAvailablePlaceholders(id))
              if (!action.equals("search") || key(k).contains(key(arg))) found.add("%" + k + "%");
        if (found.isEmpty()) who.sendMessage("Нет ключей");
        for (int i = 0; i < found.size(); i += 8)
          who.sendMessage(String.join(" ", found.subList(i, Math.min(i + 8, found.size()))));
      }
      case "stats", "timings" -> {
        if (allowed(who, "admin")) who.sendMessage(report());
      }
      case "dump" -> {
        if (!allowed(who, "admin")) return true;
        try {
          Files.writeString(getDataFolder().toPath().resolve("dump.txt"), report());
          who.sendMessage("dump.txt");
        } catch (Exception ex) {
          who.sendMessage(ex.toString());
        }
      }
      case "cache" -> {
        if (arg.equals("clear") && allowed(who, "admin")) {
          clearCache();
          who.sendMessage("Кеш очищен");
        }
      }
      case "register", "unregister", "reload" -> {
        if (action.equals("reload") && arg.isEmpty()) {
          if (allowed(who, "reload"))
            who.sendMessage(
                reloadSettings()
                    ? settings.messages.getProperty("reloaded", "OK")
                    : settings.messages.getProperty("failed", "Error"));
        } else if (allowed(who, "admin")) {
          boolean ok =
              switch (action) {
                case "register" -> manager.load(arg);
                case "unregister" -> manager.unload(arg);
                default -> manager.reload(arg);
              };
          who.sendMessage(ok ? "OK" : "Ошибка расширения");
        }
      }
      case "skills", "skils" -> {
        if (!allowed(who, "parse")) return true;
        UUID id;
        if ((arg.isEmpty() || arg.equalsIgnoreCase("me")) && who instanceof Player p)
          id = p.getUniqueId();
        else {
          if (!allowed(who, "others")) return true;
          id = skills.find(arg);
        }
        if (id == null || skills.get(id, "name") == null) {
          who.sendMessage("Нет статистики");
          return true;
        }
        who.sendMessage(
            skills.get(id, "name")
                + " | PvP: "
                + skills.get(id, "kills")
                + " | Смерти: "
                + skills.get(id, "deaths")
                + " | K/D: "
                + skills.get(id, "kd")
                + " | Мобы: "
                + skills.get(id, "mob_kills")
                + " | Время: "
                + skills.get(id, "playtime"));
      }
      case "offline" -> {
        if (!allowed(who, "parse") || !allowed(who, "others")) return true;
        UUID id = skills.find(arg);
        if (id == null || skills.get(id, "name") == null || a.length < 3) {
          who.sendMessage("/papi offline <ник|UUID> <текст>");
          return true;
        }
        who.sendMessage(
            setOfflinePlaceholders(id, String.join(" ", Arrays.copyOfRange(a, 2, a.length))));
      }
      case "parserel" -> {
        if (a.length < 4) {
          who.sendMessage("/papi parserel <наблюдатель> <цель> <текст>");
          return true;
        }
        if (!allowed(who, "parse")) return true;
        Player v = player(who, arg), t = player(who, a[2]);
        if (v != null && t != null)
          who.sendMessage(
              setRelationalPlaceholders(
                  v, t, String.join(" ", Arrays.copyOfRange(a, 3, a.length))));
      }
      case "test", "bcparse", "parse" -> {
        if (!allowed(who, "parse")) return true;
        boolean test = action.equals("test");
        if (a.length < (test ? 2 : 3)) {
          who.sendMessage("/papi parse <me|server|ник> <текст>");
          return true;
        }
        if (action.equals("bcparse") && !allowed(who, "broadcast")) return true;
        Player p = null;
        if (test) {
          if (who instanceof Player self) p = self;
        } else if (!arg.equalsIgnoreCase("server") && !arg.equals("--null")) {
          p = player(who, arg);
          if (p == null) return true;
        }
        String text = String.join(" ", Arrays.copyOfRange(a, test ? 1 : 2, a.length));
        long begin = System.nanoTime();
        String output = setPlaceholders(p, text);
        if (action.equals("bcparse")) getServer().broadcastMessage(output);
        else
          who.sendMessage(
              test ? output + " | " + (System.nanoTime() - begin) / 1000 + " µs" : output);
      }
      default ->
          who.sendMessage(
              "/papi help | version | list | info [id] | placeholders <id> | search <key> | skills"
                  + " [ник] | offline | parse <me|server|ник> <текст> | parserel | test | bcparse |"
                  + " stats | timings | cache clear | dump | reload [id] | register <jar> |"
                  + " unregister <id> | cloud list");
    }
    return true;
  }
}
