package org.eclipse.lsp4j.debug;

public interface VariablePresentationHintAttributes {
  String STATIC = "static";
  String CONSTANT = "constant";
  String READ_ONLY = "readOnly";
  String RAW_STRING = "rawString";
  String HAS_OBJECT_ID = "hasObjectId";
  String CAN_HAVE_OBJECT_ID = "canHaveObjectId";
  String HAS_SIDE_EFFECTS = "hasSideEffects";
  String HAS_DATA_BREAKPOINT = "hasDataBreakpoint";
}
