package org.eclipse.lsp4j.debug;

public interface StoppedEventArgumentsReason {
  String STEP = "step";
  String BREAKPOINT = "breakpoint";
  String EXCEPTION = "exception";
  String PAUSE = "pause";
  String ENTRY = "entry";
  String GOTO = "goto";
  String FUNCTION_BREAKPOINT = "function breakpoint";
  String DATA_BREAKPOINT = "data breakpoint";
  String INSTRUCTION_BREAKPOINT = "instruction breakpoint";
}
