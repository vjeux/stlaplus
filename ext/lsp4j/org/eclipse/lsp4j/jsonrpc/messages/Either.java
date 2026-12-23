package org.eclipse.lsp4j.jsonrpc.messages;

import java.util.Objects;

/** One of two values. */
public class Either<L, R> {
  private final L left;
  private final R right;
  protected Either(L l, R r) { left = l; right = r; }
  public static <L, R> Either<L, R> forLeft(L l) { return new Either<>(l, null); }
  public static <L, R> Either<L, R> forRight(R r) { return new Either<>(null, r); }
  public L getLeft() { return left; }
  public R getRight() { return right; }
  public Object get() { return left != null ? left : right; }
  public boolean isLeft() { return left != null; }
  public boolean isRight() { return right != null; }
  public boolean equals(Object o) { return o instanceof Either && Objects.equals(left, ((Either<?, ?>) o).left) && Objects.equals(right, ((Either<?, ?>) o).right); }
  public int hashCode() { return isLeft() ? left.hashCode() : right == null ? 0 : right.hashCode(); }
  public String toString() { return "Either [\n  left = " + left + "\n  right = " + right + "\n]"; }
}
