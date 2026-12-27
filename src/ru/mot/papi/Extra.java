package ru.mot.papi;

import cn.nukkit.*;
import java.lang.management.ManagementFactory;
import java.time.*;
import java.util.*;

final class Extra {
  static String get(Player p, String k) {
    Server s = Server.getInstance();
    Runtime rt = Runtime.getRuntime();
    long up = ManagementFactory.getRuntimeMXBean().getUptime() / 1000;
    Object result =
        switch (k) {
          case "server_core" -> "MOT-Performance";
          case "server_cpu_usage" -> {
            double usage =
                ((com.sun.management.OperatingSystemMXBean)
                        ManagementFactory.getOperatingSystemMXBean())
                    .getProcessCpuLoad();
            yield usage < 0 ? null : String.format(Locale.ROOT, "%.2f", usage * 100);
          }
          case "server_name" -> s.getName();
          case "server_version" -> s.getVersion();
          case "server_java_version" -> System.getProperty("java.version");
          case "server_free_slots" -> s.getMaxPlayers() - s.getOnlinePlayersCount();
          case "server_online_percent" ->
              100L * s.getOnlinePlayersCount() / Math.max(1, s.getMaxPlayers());
          case "server_uptime" -> up;
          case "server_uptime_formatted" -> Skills.duration(up, "");
          case "server_memory_free" -> (rt.maxMemory() - rt.totalMemory() + rt.freeMemory()) >> 20;
          case "server_memory_percent" ->
              (rt.totalMemory() - rt.freeMemory()) * 100 / rt.maxMemory();
          case "server_time" -> LocalTime.now().withNano(0);
          case "server_date" -> LocalDate.now();
          case "server_plugins" -> s.getPluginManager().getPlugins().size();
          case "server_chunks", "mot_loaded_chunks" ->
              s.getLevels().values().stream().mapToInt(l -> l.getChunks().size()).sum();
          case "server_entities", "mot_active_entities" ->
              s.getLevels().values().stream().mapToInt(l -> l.getEntities().length).sum();
          case "mot_network_upload" -> s.getNetwork().getUpload();
          case "mot_network_download" -> s.getNetwork().getDownload();
          case "server_mspt" ->
              s.getTickSample() == null
                  ? null
                  : String.format(Locale.ROOT, "%.2f", s.getTickSample().mspt());
          case "mot_tps_color" ->
              s.getTicksPerSecond() >= 19 ? "§a" : s.getTicksPerSecond() >= 16 ? "§e" : "§c";
          default -> p == null ? null : player(p, k);
        };
    return Objects.toString(result, null);
  }

  static Object player(Player p, String k) {
    var level = p.getLevel();
    var c = p.getLoginChainData();
    var inv = p.getInventory();
    var hand = inv.getItemInHand();
    return switch (k) {
      case "player_health_percent" ->
          Math.round(p.getHealth() * 100 / Math.max(1, p.getMaxHealth()));
      case "player_health_bar" -> {
        int n = Math.clamp(Math.round(p.getHealth() * 10 / Math.max(1, p.getMaxHealth())), 0, 10);
        yield "§c" + "♥".repeat(n) + "§7" + "♥".repeat(10 - n);
      }
      case "player_saturation" -> p.getFoodData().getFoodSaturationLevel();
      case "player_exp" -> p.getExperience();
      case "player_ping_color" -> p.getPing() < 60 ? "§a" : p.getPing() < 130 ? "§e" : "§c";
      case "player_flying" -> p.getAdventureSettings().get(AdventureSettings.Type.FLYING);
      case "player_sneaking" -> p.isSneaking();
      case "player_sprinting" -> p.isSprinting();
      case "player_on_ground" -> p.isOnGround();
      case "player_is_op" -> p.isOp();
      case "player_yaw" -> p.getYaw();
      case "player_pitch" -> p.getPitch();
      case "player_direction" -> p.getDirection();
      case "player_xuid" -> Objects.toString(c.getXUID(), "");
      case "player_exp_percent" ->
          (long) p.getExperience()
              * 100
              / Math.max(1, Player.calculateRequireExperience(p.getExperienceLevel()));
      case "player_armor" ->
          Arrays.stream(inv.getArmorContents()).mapToInt(i -> i.getArmorPoints()).sum();
      case "player_biome" -> cn.nukkit.level.biome.Biome.getBiome(level.getBiomeId(p)).getName();
      case "bedrock_transport" ->
          p.getNetworkSession() instanceof cn.nukkit.network.session.NetherNetPlayerSession
              ? "NetherNet"
              : "RakNet";
      case "world_difficulty" -> p.getServer().getDifficulty();
      case "bedrock_version" -> c.getGameVersion();
      case "bedrock_protocol" -> p.protocol;
      case "bedrock_device", "bedrock_platform" ->
          switch (c.getDeviceOS()) {
            case 1 -> "Android";
            case 2 -> "iOS";
            case 7 -> "Windows";
            case 11 -> "PlayStation";
            case 12 -> "Switch";
            case 13 -> "Xbox";
            default -> "OS-" + c.getDeviceOS();
          };
      case "bedrock_input_mode" ->
          switch (c.getCurrentInputMode()) {
            case 1 -> "Mouse";
            case 2 -> "Touch";
            case 3 -> "Controller";
            default -> "Unknown";
          };
      case "bedrock_language" -> c.getLanguageCode();
      case "bedrock_ui_profile" -> c.getUIProfile();
      case "bedrock_render_distance" -> p.getViewDistance();
      case "bedrock_requested_radius" -> p.getRequestedRadius();
      case "bedrock_adaptive_radius", "mot_radius_limit" -> p.getAdaptiveLimit();
      case "world_entities" -> level.getEntities().length;
      case "world_chunks" -> level.getChunks().size();
      case "world_spawn_x" -> level.getSpawnLocation().getFloorX();
      case "world_spawn_y" -> level.getSpawnLocation().getFloorY();
      case "world_spawn_z" -> level.getSpawnLocation().getFloorZ();
      case "world_is_day" -> level.isDaytime();
      case "world_is_night" -> !level.isDaytime();
      case "world_is_raining" -> level.isRaining();
      case "world_weather" ->
          level.isThundering() ? "thunder" : level.isRaining() ? "rain" : "clear";
      case "world_time_formatted" ->
          LocalTime.ofSecondOfDay(Math.floorMod(level.getTime() + 6000, 24000) * 36L / 10)
              .withSecond(0);
      case "inventory_item_in_hand" -> hand.getNamespaceId();
      case "inventory_item_name" -> hand.getName();
      case "inventory_item_count" -> hand.getCount();
      case "inventory_item_durability" -> Math.max(0, hand.getMaxDurability() - hand.getDamage());
      case "inventory_helmet" -> inv.getHelmet().getName();
      case "inventory_chestplate" -> inv.getChestplate().getName();
      case "inventory_leggings" -> inv.getLeggings().getName();
      case "inventory_boots" -> inv.getBoots().getName();
      default -> {
        if (!k.startsWith("inventory_")) yield null;
        int used = 0, total = 0;
        String id = k.replaceFirst("^inventory_(amount|has)_", "");
        if (!id.contains(":")) id = "minecraft:" + id;
        for (int i = 0; i < inv.getSize(); i++) {
          var item = inv.getItem(i);
          if (!item.isNull()) {
            used++;
            if (id.equals(item.getNamespaceId())) total += item.getCount();
          }
        }
        yield switch (k) {
          case "inventory_used_slots" -> used;
          case "inventory_free_slots" -> inv.getSize() - used;
          case "inventory_is_full" -> inv.getSize() == used;
          default ->
              k.startsWith("inventory_amount_")
                  ? Integer.toString(total)
                  : k.startsWith("inventory_has_") ? Boolean.toString(total > 0) : null;
        };
      }
    };
  }
}
