package org.jline.reader;

import java.io.IOException;
import java.util.List;

public interface History {
  void load(java.nio.file.Path file) throws IOException;
  void add(String line);
  List<String> lines();
  /** Appends what is new to the file. */
  void save() throws IOException;
}
