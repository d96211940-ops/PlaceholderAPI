package ru.mot.papi;

import cn.nukkit.event.*;

public final class PapiEvent extends Event {
  private static final HandlerList handlers = new HandlerList();

  public static HandlerList getHandlers() {
    return handlers;
  }

  public enum Kind {
    REGISTER,
    UNREGISTER,
    LOADED,
    RELOAD,
    ERROR,
    CACHE_CLEAR
  }

  public final Kind kind;
  public final String id;

  PapiEvent(Kind kind, String id) {
    this.kind = kind;
    this.id = id;
  }
}
