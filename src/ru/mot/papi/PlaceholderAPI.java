package ru.mot.papi;

import cn.nukkit.Player;
import cn.nukkit.TickSample;
import cn.nukkit.command.*;
import cn.nukkit.event.*;
import cn.nukkit.event.plugin.PluginDisableEvent;
import cn.nukkit.plugin.*;
import java.nio.file.Files;
import java.util.*;

public final class PlaceholderAPI extends PluginBase implements Listener {
    @FunctionalInterface public interface Expansion {
        String resolve(Player player, String parameter);
    }
    private record Entry(Plugin owner, Expansion handler) {}
    private final Map<String,Entry> registry = new TreeMap<>();
    private Properties constants = new Properties();
    private boolean parsing;
    private long nextWarning;
    private static String key(String id) { return id.toLowerCase(Locale.ROOT); }

    @Override public void onEnable() {
        saveResource("constants.properties", false);
        if (!readConstants()) getLogger().warning("Константы не загружены");
        register(this,"custom",(p,k)->constants.getProperty(k));
        for (String id : List.of("player","world","mot","server"))
            register(this,id,(p,k)->builtin(p,id+"_"+key(k)));
        getServer().getPluginManager().registerEvents(this,this);
    }
    @Override public void onDisable() { registry.clear(); }
    @EventHandler public void disabled(PluginDisableEvent event) {
        registry.values().removeIf(e -> e.owner() == event.getPlugin());
    }
    private boolean readConstants() {
        try (var reader = Files.newBufferedReader(getDataFolder().toPath().resolve("constants.properties"))) {
            Properties next = new Properties();
            next.load(reader);
            for (String k : next.stringPropertyNames())
                if (!k.matches("[a-zA-Z0-9_.:-]{1,128}") || next.getProperty(k).length()>4096)
                    throw new IllegalArgumentException("Invalid constant");
            constants = next;
            return true;
        } catch (Exception ex) {
            getLogger().warning("constants.properties: " + ex.getClass().getSimpleName());
            return false;
        }
    }
    private void check() {
        if (!getServer().isPrimaryThread() || !isEnabled())
            throw new IllegalStateException("PlaceholderAPI requires main thread and enabled plugin");
    }
    public boolean register(Plugin owner, String id, Expansion handler) {
        check();
        if (!owner.isEnabled() || !id.matches("[A-Za-z][A-Za-z0-9]{0,31}"))
            throw new IllegalArgumentException("Invalid owner or identifier");
        return registry.putIfAbsent(key(id),new Entry(owner,Objects.requireNonNull(handler))) == null;
    }
    public boolean unregister(Plugin owner, String id) {
        check();
        Entry e = registry.get(key(id));
        return e != null && e.owner()==owner && owner!=this && registry.remove(key(id),e);
    }
    public List<String> identifiers() { check(); return List.copyOf(registry.keySet()); }
    public String setPlaceholders(Player player, String text) {
        check();
        if (parsing) return text;
        parsing = true;
        try {
            return Parser.parse(text,(id,param)->{
                Entry e = registry.get(id);
                if (e==null || !e.owner().isEnabled()) return null;
                try { return e.handler().resolve(player,param); }
                catch (RuntimeException ex) {
                    if (System.currentTimeMillis() >= nextWarning) {
                        nextWarning = System.currentTimeMillis()+10000;
                        getLogger().warning(id+" ("+e.owner().getName()+"): "+ex.getClass().getSimpleName());
                    }
                    return null;
                }
            });
        } finally { parsing=false; }
    }
    public List<String> setPlaceholders(Player p, List<String> lines) {
        check();
        return lines.stream().map(line -> setPlaceholders(p,line)).toList();
    }
    private static String decimal(double v) {
        return String.format(Locale.ROOT,"%.2f",v);
    }
    private String builtin(Player p, String k) {
        var s = getServer();
        TickSample t = s.getTickSample();
        Runtime rt = Runtime.getRuntime();
        Object value = switch(k) {
            case "server_online" -> s.getOnlinePlayersCount();
            case "server_max_players" -> s.getMaxPlayers();
            case "server_motd" -> s.getMotd();
            case "server_worlds" -> s.getLevels().size();
            case "server_memory_used" -> (rt.totalMemory()-rt.freeMemory()) >> 20;
            case "server_memory_max" -> rt.maxMemory() >> 20;
            case "server_tps" -> decimal(s.getTicksPerSecond());
            case "mot_tps" -> t==null ? null : decimal(t.tps());
            case "mot_mspt" -> t==null ? null : decimal(t.mspt());
            case "mot_percent" -> t==null ? null : t.percent();
            default -> p==null ? null : switch(k) {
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
                case "mot_label" -> t==null ? null : t.label(p.getPing());
                default -> null;
            };
        };
        return value==null ? null : value.toString();
    }
    private static boolean allowed(CommandSender who, String node) {
        if (who.hasPermission("papi."+node)) return true;
        who.sendMessage("Нет права papi."+node);
        return false;
    }
    @Override public boolean onCommand(CommandSender who, Command cmd, String label, String[] a) {
        if (!allowed(who,"use")) return true;
        switch (a.length==0 ? "help" : key(a[0])) {
            case "list" -> who.sendMessage("Расширения: "+String.join(", ",identifiers()));
            case "info" -> {
                if (a.length==1) who.sendMessage("PlaceholderAPI "+getDescription().getVersion()+" | /papi info <id>");
                else {
                    Entry e = registry.get(key(a[1]));
                    who.sendMessage(e==null ? "Расширение не найдено" : key(a[1])+" → "+e.owner().getName());
                }
            }
            case "reload" -> {
                if (allowed(who,"reload")) who.sendMessage(readConstants() ?
                    "Константы обновлены" : "Ошибка чтения, сохранены предыдущие значения");
            }
            case "parse" -> {
                if (!allowed(who,"parse")) return true;
                if (a.length<3) { who.sendMessage("/papi parse <me|server|ник> <текст>"); return true; }
                Player p = null;
                if ("me".equalsIgnoreCase(a[1])) {
                    if (!(who instanceof Player self)) { who.sendMessage("Укажите ник или server"); return true; }
                    p = self;
                } else if (!"server".equalsIgnoreCase(a[1])) {
                    if (!allowed(who,"others")) return true;
                    p = getServer().getPlayerExact(a[1]);
                    if (p==null) { who.sendMessage("Игрок не найден"); return true; }
                }
                who.sendMessage(setPlaceholders(p,String.join(" ",Arrays.copyOfRange(a,2,a.length))));
            }
            default -> who.sendMessage("/papi help | list | info [id] | reload | parse <me|server|ник> <текст>");
        }
        return true;
    }
}
