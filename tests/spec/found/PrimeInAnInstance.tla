---- MODULE PrimeInAnInstance ----
\* The module has an x and a y of its own, and the instance puts the other one or an expression in their place: x' and UNCHANGED x are something else in there.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, y, out
P(n, e) == Print(<<n, e>>, e)
vars == <<x, y>>
J == INSTANCE PrimeInAnInstanceIn WITH x <- y, y <- x
K(p) == INSTANCE PrimeInAnInstanceIn WITH x <- p, y <- p + x
A(k) == <<J!Same(k), J!Both(k), J!Nxt(k), K(y)!Same(k), K(1)!Both(k), K(x + 1)!Nxt(k)>>
B(k) == IF k > 90 THEN 0 ELSE J!Nxt(k) + K(k)!Nxt(1)
Init == x = 0 /\ y = 5 /\ out = <<>>
Next == x < 4 /\ x' = x + 1 /\ y' = (IF x = 2 THEN y + 1 ELSE y) /\ out' = <<A(x), B(x)>>
====
