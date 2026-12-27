package ru.mot.papi;

import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.jar.JarFile;
import javax.net.ssl.HttpsURLConnection;

final class Cloud {
  record Package(String version, URI url, String digest) {}

  private final Map<String, Package> packages = new TreeMap<>();
  private final Path folder;
  private static final int LIMIT = 8388608;

  Cloud(Path dir) throws IOException {
    folder = dir.resolve("downloads");
    Properties props = Settings.read(dir.resolve("cloud.properties"));
    for (String id : props.stringPropertyNames()) {
      String[] a = props.getProperty(id).split("\\|", -1);
      if (!id.matches("[A-Za-z][A-Za-z0-9]{0,31}")
          || a.length != 3
          || !a[2].matches("[a-fA-F0-9]{64}")) throw new IOException("cloud.properties: " + id);
      URI uri = URI.create(a[1]);
      if (!"https".equals(uri.getScheme()) || uri.getHost() == null || uri.getUserInfo() != null)
        throw new IOException("HTTPS required");
      packages.put(id, new Package(a[0], uri, a[2]));
    }
  }

  String list() {
    return packages.isEmpty()
        ? "Каталог пуст. Настройте cloud.properties"
        : String.join(", ", packages.keySet());
  }

  String info(String id) {
    Package p = packages.get(id);
    return p == null ? "Нет записи" : id + " " + p.version + " " + p.url.getHost() + " " + p.digest;
  }

  boolean has(String id) {
    return packages.containsKey(id);
  }

  static void validate(byte[] bytes, String digest) throws Exception {
    if (bytes.length > LIMIT
        || !HexFormat.of()
            .formatHex(MessageDigest.getInstance("SHA-256").digest(bytes))
            .equalsIgnoreCase(digest)) throw new IOException("SHA-256 mismatch or oversized file");
  }

  void download(String id) throws Exception {
    Package p = Objects.requireNonNull(packages.get(id));
    HttpsURLConnection http = (HttpsURLConnection) p.url.toURL().openConnection();
    http.setInstanceFollowRedirects(false);
    http.setConnectTimeout(5000);
    http.setReadTimeout(8000);
    byte[] bytes;
    try {
      if (http.getResponseCode() != 200) throw new IOException("HTTP " + http.getResponseCode());
      try (var in = http.getInputStream()) {
        bytes = in.readNBytes(LIMIT + 1);
      }
    } finally {
      http.disconnect();
    }
    validate(bytes, p.digest);
    Files.createDirectories(folder);
    Path tmp = Files.createTempFile(folder, "cloud-", ".tmp");
    try {
      Files.write(tmp, bytes);
      try (JarFile jar = new JarFile(tmp.toFile())) {
        if (jar.getManifest() == null
            || jar.getManifest().getMainAttributes().getValue("Papi-Expansion") == null)
          throw new IOException("Papi-Expansion missing");
      }
      Files.move(tmp, folder.resolve(id + ".jar"), StandardCopyOption.REPLACE_EXISTING);
    } finally {
      Files.deleteIfExists(tmp);
    }
  }
}
