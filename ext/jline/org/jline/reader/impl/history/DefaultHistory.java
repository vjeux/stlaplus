package org.jline.reader.impl.history;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import org.jline.reader.History;

/** Lines typed before, kept in a file: `milliseconds:line` with backslashes doubled. */
public class DefaultHistory implements History {
  private static final int SIZE = 500;
  private final List<String> lines = new ArrayList<>();
  private final List<Long> times = new ArrayList<>();
  private Path file;
  private int saved;

  public void load(Path p) throws IOException {
    file = p;
    if (!Files.exists(p)) return;
    for (String l : Files.readAllLines(p, StandardCharsets.UTF_8)) {
      int i = l.indexOf(':');
      if (i < 0) throw new IllegalArgumentException("Bad history file syntax! The history file `" + p + "` may be an older history: please remove it or use a different history file.");
      try { times.add(Long.parseLong(l.substring(0, i))); } catch (NumberFormatException e) { throw new IllegalArgumentException("Bad history file syntax! The history file `" + p + "` may be an older history: please remove it or use a different history file."); }
      StringBuilder b = new StringBuilder();
      for (int k = i + 1; k < l.length(); k++) {
        char c = l.charAt(k);
        if (c == '\\' && k + 1 < l.length()) { c = l.charAt(++k); b.append(c == 'n' ? '\n' : c == 'r' ? '\r' : c); } else b.append(c);
      }
      lines.add(b.toString());
    }
    saved = lines.size();
    trim();
  }
  private void trim() { while (lines.size() > SIZE) { lines.remove(0); times.remove(0); if (saved > 0) saved--; } }
  public void add(String l) {
    if (l.startsWith(" ") || !lines.isEmpty() && l.equals(lines.get(lines.size() - 1))) return;
    lines.add(l);
    times.add(System.currentTimeMillis());
    trim();
  }
  public List<String> lines() { return lines; }
  public void save() throws IOException {
    if (file == null || saved == lines.size()) return;
    if (file.toAbsolutePath().getParent() != null) Files.createDirectories(file.toAbsolutePath().getParent());
    try (Writer w = new OutputStreamWriter(new FileOutputStream(file.toFile(), true), StandardCharsets.UTF_8)) {
      for (; saved < lines.size(); saved++) w.write(times.get(saved) + ":" + lines.get(saved).replace("\\", "\\\\").replace("\n", "\\n").replace("\r", "\\r") + "\n");
    }
  }
}
