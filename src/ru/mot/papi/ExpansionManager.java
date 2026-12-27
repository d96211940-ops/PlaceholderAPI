package ru.mot.papi;

import java.io.*;
import java.net.URLClassLoader;
import java.nio.file.*;
import java.util.*;
import java.util.jar.JarFile;

public final class ExpansionManager implements AutoCloseable {
  private final PlaceholderAPI api;
  private final Path dir;

  private record Loaded(Path path, URLClassLoader loader, PlaceholderExpansion instance) {}

  private final Map<String, Loaded> active = new TreeMap<>();

  ExpansionManager(PlaceholderAPI api) throws IOException {
    this.api = api;
    dir = Files.createDirectories(api.getDataFolder().toPath().resolve("expansions")).toRealPath();
  }

  private static String key(String id) {
    return id.toLowerCase(Locale.ROOT);
  }

  public PlaceholderExpansion getExpansion(String id) {
    Loaded l = active.get(key(id));
    return l == null ? null : l.instance;
  }

  public void loadAll() throws IOException {
    try (var stream = Files.list(dir)) {
      for (Path p : stream.sorted().toList())
        if (p.toString().endsWith(".jar")) load(p.getFileName().toString());
    }
    new PapiEvent(PapiEvent.Kind.LOADED, "").call();
  }

  public boolean load(String name) {
    api.check();
    if (!name.matches("[a-zA-Z0-9._-]+\\.jar")) return false;
    Path file = dir.resolve(name);
    if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) return false;
    URLClassLoader loader = null;
    PlaceholderExpansion instance = null;
    try (JarFile jar = new JarFile(file.toFile())) {
      String clazz = jar.getManifest().getMainAttributes().getValue("Papi-Expansion");
      loader =
          new URLClassLoader(
              new java.net.URL[] {file.toUri().toURL()}, getClass().getClassLoader());
      instance =
          Class.forName(clazz, true, loader)
              .asSubclass(PlaceholderExpansion.class)
              .getConstructor()
              .newInstance();
      String id = key(instance.getIdentifier());
      String dep = instance.getRequiredPlugin();
      if (dep != null
          && !api.getServer()
              .getPluginManager()
              .isPluginEnabled(api.getServer().getPluginManager().getPlugin(dep)))
        throw new IOException("Missing " + dep);
      if (!api.register(api, id, instance::onRequest)) throw new IOException("Duplicate " + id);
      active.put(id, new Loaded(file, loader, instance));
      return true;
    } catch (Exception | LinkageError e) {
      api.getLogger().warning(name + ": " + e);
      dispose(loader, instance);
      return false;
    }
  }

  private void dispose(URLClassLoader loader, PlaceholderExpansion instance) {
    try {
      if (instance != null) instance.close();
    } catch (Exception | LinkageError e) {
      api.getLogger().warning(e.toString());
    }
    try {
      if (loader != null) loader.close();
    } catch (IOException e) {
      api.getLogger().warning(e.toString());
    }
  }

  public boolean unload(String id) {
    api.check();
    return remove(key(id));
  }

  private boolean remove(String id) {
    Loaded l = active.remove(id);
    if (l == null) return false;
    api.drop(id);
    dispose(l.loader, l.instance);
    return true;
  }

  public boolean reload(String id) {
    api.check();
    Loaded l = active.get(key(id));
    return l != null && unload(id) && load(l.path.getFileName().toString());
  }

  void dependencyDisabled(String name) {
    for (String id : List.copyOf(active.keySet()))
      if (name.equalsIgnoreCase(active.get(id).instance.getRequiredPlugin())) remove(id);
  }

  public void close() {
    for (String id : List.copyOf(active.keySet())) remove(id);
  }
}
