package org.junit.rules;

import java.io.File;
import java.io.IOException;

public class TemporaryFolder extends ExternalResource {
  private final File parent;
  private File folder;
  public TemporaryFolder() { this(null); }
  public TemporaryFolder(File parent) { this.parent = parent; }
  @Override protected void before() throws Throwable { create(); }
  @Override protected void after() { delete(); }
  public void create() throws IOException { folder = make(parent); }
  private static File make(File dir) throws IOException { File f = File.createTempFile("junit", "", dir); f.delete(); f.mkdir(); return f; }
  public File getRoot() { if (folder == null) throw new IllegalStateException("the temporary folder has not yet been created"); return folder; }
  public File newFile(String name) throws IOException { File f = new File(getRoot(), name); if (!f.createNewFile()) throw new IOException("a file with the name '" + name + "' already exists in the test folder"); return f; }
  public File newFile() throws IOException { return File.createTempFile("junit", null, getRoot()); }
  public File newFolder(String... names) throws IOException { File f = getRoot(); for (String n : names) { f = new File(f, n); f.mkdir(); } return f; }
  public File newFolder() throws IOException { return make(getRoot()); }
  public void delete() { if (folder != null) remove(folder); }
  private static void remove(File f) { File[] l = f.listFiles(); if (l != null) for (File x : l) remove(x); f.delete(); }
}
