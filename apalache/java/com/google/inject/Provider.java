package com.google.inject;

/** Something that makes a value. */
public interface Provider<T> { T get(); }
