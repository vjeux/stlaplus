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

import java.util.concurrent.atomic.AtomicReferenceFieldUpdater;

abstract class INodeBase<K, V> extends BasicNode {

    // The port has no fields by name.
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static final AtomicReferenceFieldUpdater<INodeBase<?, ?>, MainNode<?, ?>> updater =
            new AtomicReferenceFieldUpdater<INodeBase<?, ?>, MainNode<?, ?>>() {
                @Override public boolean compareAndSet(INodeBase<?, ?> o, MainNode<?, ?> a, MainNode<?, ?> b) { synchronized (o) { if (o.mainnode != a) return false; ((INodeBase) o).mainnode = b; return true; } }
                @Override public boolean weakCompareAndSet(INodeBase<?, ?> o, MainNode<?, ?> a, MainNode<?, ?> b) { return compareAndSet(o, a, b); }
                @Override public void set(INodeBase<?, ?> o, MainNode<?, ?> v) { synchronized (o) { ((INodeBase) o).mainnode = v; } }
                @Override public void lazySet(INodeBase<?, ?> o, MainNode<?, ?> v) { set(o, v); }
                @Override public MainNode<?, ?> get(INodeBase<?, ?> o) { return o.mainnode; }
            };

    static final Object RESTART = new Object();

    static final Object NO_SUCH_ELEMENT_SENTINEL = new Object();

    public volatile MainNode<K, V> mainnode = null;

    public final Gen gen;

    public INodeBase(Gen generation) {
        gen = generation;
    }

    public BasicNode prev() {
        return null;
    }

}
