package ru.mot.papi;

import cn.nukkit.Player;
import java.util.List;

public abstract class PlaceholderExpansion implements AutoCloseable {
  public abstract String getIdentifier();

  public abstract String getAuthor();

  public abstract String getVersion();

  public String getRequiredPlugin() {
    return null;
  }

  public List<String> getPlaceholders() {
    return List.of();
  }

  public abstract String onRequest(Player player, String params);

  public String onRelation(Player viewer, Player target, String params) {
    return null;
  }

  public void close() {}
}
