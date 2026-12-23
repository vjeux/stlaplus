package org.eclipse.lsp4j.debug;

public interface VariablePresentationHintKind {
  String PROPERTY = "property";
  String METHOD = "method";
  String CLASS = "class";
  String DATA = "data";
  String EVENT = "event";
  String BASE_CLASS = "baseClass";
  String INNER_CLASS = "innerClass";
  String INTERFACE = "interface";
  String MOST_DERIVED_CLASS = "mostDerivedClass";
  String VIRTUAL = "virtual";
  String DATA_BREAKPOINT = "dataBreakpoint";
}
