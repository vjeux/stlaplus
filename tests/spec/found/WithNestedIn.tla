---- MODULE WithNestedIn ----
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANT k
VARIABLE x
J == INSTANCE WithNestedInside WITH k <- k + 1, x <- x + 1
P(y) == INSTANCE WithNestedInside WITH k <- k + 2, x <- y + x
D(a) == J!D(a) + P(a)!E(a)
E(a) == IF a = 0 THEN k ELSE D(a) + J!E(x)
====
