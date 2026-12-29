---- MODULE WithNestedInside ----
EXTENDS Integers, TLC
CONSTANT k
VARIABLE x
D(a) == a + 10 * x + k
E(a) == D(a) + D(x)
====
