package example;

import cn.nukkit.Player;
import java.util.List;
import ru.mot.papi.PlaceholderExpansion;

public final class Welcome extends PlaceholderExpansion {
  public String getIdentifier() {
    return "welcome";
  }

  public String getAuthor() {
    return "MOT-Performance";
  }

  public String getVersion() {
    return "1.0.0";
  }

  public List<String> getPlaceholders() {
    return List.of("welcome_hello", "rel_welcome_pair");
  }

  public String onRequest(Player player, String params) {
    return params.equals("hello")
        ? "Привет, " + (player == null ? "сервер" : player.getName())
        : null;
  }

  public String onRelation(Player viewer, Player target, String params) {
    return params.equals("pair") ? viewer.getName() + "/" + target.getName() : null;
  }
}
