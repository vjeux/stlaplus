package java.util;

final class RegularEnumSet<E extends Enum<E>> extends EnumSet<E> { RegularEnumSet(Class<E> c, E[] l) { super(c, l); } }
