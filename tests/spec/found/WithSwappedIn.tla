---- MODULE WithSwappedIn ----
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANT k
VARIABLES x, y
D(a) == 100 * x + 10 * y + a + k
E(a) == IF a > 3 THEN D(a) ELSE D(a + 1) + D(a)
====
