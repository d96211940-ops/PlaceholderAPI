package test;
import ru.mot.papi.PlaceholderAPI;
import cn.nukkit.event.*;
import cn.nukkit.event.player.PlayerJoinEvent;
import cn.nukkit.plugin.PluginBase;
import java.util.List;

public final class Probe extends PluginBase implements Listener {
    private PlaceholderAPI api;
    private static void verify(boolean ok) {
        if (!ok) throw new AssertionError("Probe failure");
    }
    public void onEnable() {
        api = (PlaceholderAPI)getServer().getPluginManager().getPlugin("PlaceholderAPI");
        verify(api.register(this,"demo",(p,k)->switch(k) {
            case "error" -> throw new IllegalStateException();
            case "loop" -> api.setPlaceholders(p,"%demo_loop%");
            default -> "value-"+k;
        }));
        verify(!api.register(this,"Demo",(p,k)->"overwrite"));
        verify(!api.unregister(this,"mot"));
        verify(api.setPlaceholders(null,List.of("%demo_A_B%","%demo_error%","%demo_loop%","%player_name%"))
            .equals(List.of("value-A_B","%demo_error%","%demo_loop%","%player_name%")));
        verify(api.register(this,"temp",(p,k)->"test"));
        verify(api.unregister(this,"TEMP"));
        getServer().getPluginManager().registerEvents(this,this);
        getServer().getScheduler().scheduleDelayedTask(this, () -> {
            getServer().getPluginManager().disablePlugin(this);
            verify(!api.identifiers().contains("demo"));
            getLogger().info("PASS owner cleanup");
        }, 600);
        getLogger().info("PASS registry, lists, recursion, exception isolation");
    }
    @EventHandler public void join(PlayerJoinEvent event) {
        var p=event.getPlayer();
        verify(!p.hasPermission("papi.use"));
        verify(!p.hasPermission("papi.reload"));
        p.addAttachment(this,"nukkit.command.tpsbar",true);
        p.addAttachment(this,"papi.use",true);
        p.addAttachment(this,"papi.parse",true);
        verify(!p.hasPermission("papi.others"));
        verify(api.setPlaceholders(p,"%player_name%").equals(p.getName()));
        String template="%player_uuid% %player_displayname% %player_ping% %player_health% %player_max_health% %player_food% %player_level% %player_gamemode% %player_x% %player_y% %player_z% %player_world% %player_radius% %world_name% %world_online% %world_time% %mot_requested_radius% %mot_limit% %mot_label% %mot_mspt% %mot_tps% %mot_percent% %server_online% %server_max_players% %server_memory_used% %server_memory_max% %server_worlds% %server_tps%";
        verify(!api.setPlaceholders(p,template).contains("%"));
        getServer().dispatchCommand(p,"papi parse me %player_name%");
        getServer().dispatchCommand(p,"papi reload");
        getLogger().info("PASS player "+p.getName());
    }
}
