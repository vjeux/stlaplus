package java.util;

final class JumboEnumSet<E extends Enum<E>> extends EnumSet<E> { JumboEnumSet(Class<E> c, E[] l) { super(c, l); } }
