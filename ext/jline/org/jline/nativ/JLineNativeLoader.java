package org.jline.nativ;

/** tla2tools.jar does not have JLine's native part, so in Java this class is not found. */
public class JLineNativeLoader { public static boolean initialize() { throw new NoClassDefFoundError("org/jline/nativ/JLineNativeLoader"); } }
