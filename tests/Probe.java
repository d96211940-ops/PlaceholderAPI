package test;

import cn.nukkit.event.*;
import cn.nukkit.event.player.PlayerJoinEvent;
import cn.nukkit.plugin.PluginBase;
import java.util.List;
import ru.mot.papi.PlaceholderAPI;

public final class Probe extends PluginBase implements Listener {
  private PlaceholderAPI api;

  private static void verify(boolean ok) {
    if (!ok) throw new AssertionError("Probe failure");
  }

  public void onEnable() {
    api = (PlaceholderAPI) getServer().getPluginManager().getPlugin("PlaceholderAPI");
    verify(api.setPlaceholders(null, "%welcome_hello%").equals("Привет, сервер"));
    verify(api.getExpansionManager().reload("welcome"));
    verify(api.setPlaceholders(null, "%math_min(2,3)+sqrt(9)%").equals("5"));
    verify(api.setPlaceholders(null, "%math_1/0%").equals("%math_1/0%"));
    verify(api.setPlaceholders(null, "%math_{server_max_players}/2%").equals("50"));
    verify(
        api.register(
            this,
            "demo",
            (p, k) ->
                switch (k) {
                  case "error" -> throw new IllegalStateException();
                  case "loop" -> api.setPlaceholders(p, "%demo_loop%");
                  default -> "value-" + k;
                }));
    verify(!api.register(this, "Demo", (p, k) -> "overwrite"));
    verify(!api.unregister(this, "mot"));
    verify(
        api.setPlaceholders(
                null, List.of("%demo_A_B%", "%demo_error%", "%demo_loop%", "%player_name%"))
            .equals(List.of("value-A_B", "%demo_error%", "%demo_loop%", "%player_name%")));
    verify(api.register(this, "temp", (p, k) -> "test"));
    verify(api.unregister(this, "TEMP"));
    getServer().getPluginManager().registerEvents(this, this);
    getServer()
        .getScheduler()
        .scheduleDelayedTask(
            this,
            () -> {
              var one = getServer().getPlayerExact("Active1");
              var two = getServer().getPlayerExact("Active2");
              verify(
                  api.setRelationalPlaceholders(
                          one, two, "%rel_welcome_pair% %player_name% %rel_player_self%")
                      .equals("Active1/Active2 Active2 false"));
              verify(!api.setPlaceholders(null, "%mot_tick_p95%/%mot_tick_p99%").contains("%"));
              var block = one.getLevel().getBlock(one);
              var held = one.getInventory().getItemInHand();
              new cn.nukkit.event.block.BlockPlaceEvent(one, block, block, block, held).call();
              var broken =
                  new cn.nukkit.event.block.BlockBreakEvent(
                      one, block, held, new cn.nukkit.item.Item[0]);
              broken.call();
              broken.setCancelled(true);
              broken.call();
              verify(
                  api.setPlaceholders(one, "%skills_blocks_broken%/%skills_blocks_placed%")
                      .equals("1/1"));
              var old = two.getLastDamageCause();
              two.setLastDamageCause(
                  new cn.nukkit.event.entity.EntityDamageByEntityEvent(
                      one,
                      two,
                      cn.nukkit.event.entity.EntityDamageEvent.DamageCause.ENTITY_ATTACK,
                      2));
              var event =
                  new cn.nukkit.event.player.PlayerDeathEvent(
                      two, new cn.nukkit.item.Item[0], "test", 0);
              event.setCancelled(true);
              event.call();
              verify(api.setPlaceholders(one, "%skills_kills%").equals("0"));
              event.setCancelled(false);
              event.call();
              two.setLastDamageCause(old);
              verify(
                  api.setPlaceholders(one, "%skills_kills% %skils_kd% %skills_streak%")
                      .equals("1 1.00 1"));
              verify(api.setPlaceholders(two, "%skills_deaths% %skills_pvp_deaths%").equals("1 1"));
              verify(Long.parseLong(api.getSkill(one.getUniqueId(), "playtime_seconds")) > 0);
              getLogger().info("PASS PvP, cancelled death, time and relation");
              getServer().getPluginManager().disablePlugin(this);
              verify(!api.identifiers().contains("demo"));
              getLogger().info("PASS owner cleanup");
            },
            600);
    getLogger().info("PASS registry, lists, recursion, exception isolation");
  }

  @EventHandler
  public void join(PlayerJoinEvent event) {
    var p = event.getPlayer();
    verify(!p.hasPermission("papi.use"));
    verify(!p.hasPermission("papi.reload"));
    p.addAttachment(this, "nukkit.command.tpsbar", true);
    p.addAttachment(this, "papi.use", true);
    p.addAttachment(this, "papi.parse", true);
    verify(!p.hasPermission("papi.others"));
    verify(api.setPlaceholders(p, "%player_name%").equals(p.getName()));
    verify(api.compile("%skills_name%").render(p).equals(p.getName()));
    verify(api.setBracketPlaceholders(p, "{player_name}").equals(p.getName()));
    verify(api.setPlaceholders(p, "%math_{player_health}/{player_max_health}*100%").equals("100"));
    verify(!api.setPlaceholders(p, "%condition_server_status% %animation_logo%").contains("%"));
    for (String id :
        List.of("player", "inventory", "world", "server", "bedrock", "skills", "mot")) {
      for (String token : api.getAvailablePlaceholders(id)) {
        if (token.startsWith("mot_tick_") || token.equals("server_cpu_usage")) continue;
        if (api.setPlaceholders(p, "%" + token + "%").contains("%" + token + "%"))
          throw new AssertionError(token);
      }
    }
    api.parseAsync(p.getUniqueId(), "%player_name%")
        .thenAccept(value -> getLogger().info("ASYNC " + value));
    String template =
        "%player_uuid% %player_displayname% %player_ping% %player_health% %player_max_health%"
            + " %player_food% %player_level% %player_gamemode% %player_x% %player_y% %player_z%"
            + " %player_world% %player_radius% %world_name% %world_online% %world_time%"
            + " %mot_requested_radius% %mot_limit% %mot_label% %mot_mspt% %mot_tps% %mot_percent%"
            + " %server_online% %server_max_players% %server_memory_used% %server_memory_max%"
            + " %server_worlds% %server_tps%";
    verify(!api.setPlaceholders(p, template).contains("%"));
    getServer().dispatchCommand(p, "papi parse me %player_name%");
    getServer().dispatchCommand(p, "papi reload");
    getLogger().info("PASS player " + p.getName());
  }
}
