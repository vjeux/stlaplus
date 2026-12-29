package java.lang.ref;

/** Doesn't hold what it stands for, and never gives it back. */
public class PhantomReference<T> extends Reference<T> { public PhantomReference(T referent, ReferenceQueue<? super T> q) { super(null); } }
