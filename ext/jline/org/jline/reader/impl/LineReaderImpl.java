package org.jline.reader.impl;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import org.jline.reader.*;
import org.jline.terminal.Terminal;

/** Reads lines from standard input. (A terminal edits the line itself.) */
public class LineReaderImpl implements LineReader {
  private final Terminal terminal;
  private final History history;
  private final Map<String, Object> variables = new HashMap<>();
  private boolean loaded;
  private Reader in;

  public LineReaderImpl(Terminal t, History h) { terminal = t; history = h; }
  public void setVariable(String n, Object v) { variables.put(n, v); }
  public History getHistory() { return history; }

  public String readLine(String prompt) {
    if (!loaded) {
      loaded = true;
      Object f = variables.get(HISTORY_FILE);
      if (f != null) try { history.load(f instanceof Path ? (Path) f : Paths.get(f.toString())); } catch (IOException e) { }
    }
    if (in == null) in = new InputStreamReader(System.in);
    System.out.print(prompt);
    System.out.flush();
    StringBuilder b = new StringBuilder();
    try {
      while (true) {
        int c = in.read();
        if (c < 0) throw new EndOfFileException().partialLine(b.length() == 0 ? null : b.toString());
        if (c == '\n') break;
        if (c == '\r') continue;
        b.append((char) c);
      }
    } catch (IOException e) { throw new EndOfFileException().partialLine(b.length() == 0 ? null : b.toString()); }
    String s = expand(b.toString());
    if (!s.isEmpty()) history.add(s);
    return s;
  }

  /** `!!`, `!-2`, `!5`, `!?text`, `!start`, `!$` and `!#` stand for earlier lines. Text that finds none stays as it is. */
  private String expand(String l) {
    List<String> h = history.lines();
    StringBuilder b = new StringBuilder();
    for (int i = 0; i < l.length(); i++) {
      char c = l.charAt(i);
      if (c == '\\' && i + 1 < l.length() && l.charAt(i + 1) == '!') { b.append('!'); i++; continue; }
      if (c == '^' && i == 0) {
        int j = l.indexOf('^', 1), k = j < 0 ? -1 : l.indexOf('^', j + 1);
        if (j < 0 || h.isEmpty()) return l;
        String last = h.get(h.size() - 1), from = l.substring(1, j), to = l.substring(j + 1, k < 0 ? l.length() : k);
        return last.contains(from) ? last.replace(from, to) + (k < 0 ? "" : l.substring(k + 1)) : l;
      }
      if (c != '!') { b.append(c); continue; }
      if (i + 1 >= l.length()) { b.append('!'); continue; }
      c = l.charAt(++i);
      String r = null;
      if (c == '!') { if (h.isEmpty()) return l; r = h.get(h.size() - 1); }
      else if (c == '#') r = b.toString();
      else if (c == '?') { int e = l.indexOf('?', i + 1); String s = l.substring(i + 1, e < 0 ? l.length() : e); i = e < 0 ? l.length() : e; for (int k = h.size() - 1; k >= 0 && r == null; k--) if (h.get(k).contains(s)) r = h.get(k); if (r == null) return l; }
      else if (c == '$') { if (h.isEmpty()) return l; String s = h.get(h.size() - 1).trim(); r = s.substring(s.lastIndexOf(' ') + 1); }
      else if (c == ' ' || c == '\t') { b.append('!').append(c); continue; }
      else if (c == '-' || c >= '0' && c <= '9') {
        int from = i;
        if (c == '-') i++;
        while (i < l.length() && Character.isDigit(l.charAt(i))) i++;
        int n;
        try { n = Integer.parseInt(l.substring(from, i)); } catch (NumberFormatException e) { return l; }
        i--;
        int at = c == '-' ? h.size() + n : n - 1;
        if (at < 0 || at >= h.size()) return l;
        r = h.get(at);
      } else {
        String s = l.substring(i);
        i = l.length();
        for (int k = h.size() - 1; k >= 0 && r == null; k--) if (h.get(k).startsWith(s)) r = h.get(k);
        if (r == null) return l;
      }
      b.append(r);
    }
    return b.toString();
  }
}
