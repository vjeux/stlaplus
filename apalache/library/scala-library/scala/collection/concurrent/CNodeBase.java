/*
 * Scala (https://www.scala-lang.org)
 *
 * Copyright EPFL and Lightbend, Inc. dba Akka
 *
 * Licensed under Apache License 2.0
 * (http://www.apache.org/licenses/LICENSE-2.0).
 *
 * See the NOTICE file distributed with this work for
 * additional information regarding copyright ownership.
 */

package scala.collection.concurrent;

import java.util.concurrent.atomic.AtomicIntegerFieldUpdater;

abstract class CNodeBase<K, V> extends MainNode<K, V> {

    // The port has no fields by name.
    @SuppressWarnings("unchecked")
    public static final AtomicIntegerFieldUpdater<CNodeBase<?, ?>> updater =
            new AtomicIntegerFieldUpdater<CNodeBase<?, ?>>() {
                @Override public boolean compareAndSet(CNodeBase<?, ?> o, int a, int b) { synchronized (o) { if (o.csize != a) return false; o.csize = b; return true; } }
                @Override public boolean weakCompareAndSet(CNodeBase<?, ?> o, int a, int b) { return compareAndSet(o, a, b); }
                @Override public void set(CNodeBase<?, ?> o, int v) { synchronized (o) { o.csize = v; } }
                @Override public void lazySet(CNodeBase<?, ?> o, int v) { set(o, v); }
                @Override public int get(CNodeBase<?, ?> o) { return o.csize; }
            };

    public volatile int csize = -1;

    public boolean CAS_SIZE(int oldval, int nval) {
        return updater.compareAndSet(this, oldval, nval);
    }

    public void WRITE_SIZE(int nval) {
        updater.set(this, nval);
    }

    public int READ_SIZE() {
        return updater.get(this);
    }

}
