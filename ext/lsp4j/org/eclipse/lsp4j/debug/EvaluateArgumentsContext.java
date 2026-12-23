package org.eclipse.lsp4j.debug;

public interface EvaluateArgumentsContext {
  String WATCH = "watch";
  String REPL = "repl";
  String HOVER = "hover";
  String CLIPBOARD = "clipboard";
  String VARIABLES = "variables";
}
