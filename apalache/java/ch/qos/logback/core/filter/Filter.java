package ch.qos.logback.core.filter;

import ch.qos.logback.core.spi.ContextAwareBase;

public abstract class Filter<E> extends ContextAwareBase { public abstract boolean denies(E e); }
