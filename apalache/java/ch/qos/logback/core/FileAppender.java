package ch.qos.logback.core;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;

/** Adds to a file, and makes the directories above it. */
public final class FileAppender<E> extends OutputStreamAppender<E> {
  private String file;
  public void setFile(String f) { file = f == null ? null : f.trim(); }
  public void start() {
    if (file == null) return;
    File d = new File(file).getAbsoluteFile().getParentFile(); if (d != null) d.mkdirs();
    try { out = new FileOutputStream(file, true); } catch (IOException e) { return; }
    super.start();
  }
}
