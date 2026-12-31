package tlc2.tool.impl;

/** What `Forms` has found out about an expression, beyond what fits into the fields of its node: `SemanticNode.known`. It stays as long as the node, so no method has to tell the collector that it uses one (`Build.LASTING` in the translator). */
public abstract class Known { Known() { } }
