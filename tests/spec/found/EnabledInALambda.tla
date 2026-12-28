---- MODULE EnabledInALambda ----
\* The same with ENABLED, in an invariant.
EXTENDS Integers, Sequences, TLC
VARIABLES n, g
Ap(F(_), x) == F(x)
E(x) == Ap(LAMBDA q : ENABLED (n' = n + 1 /\ q' = n + 1), x)
D(y) == E(n)
Inv == n = 4 \/ D(1)
Init == n = 0 /\ g = 0
Next == n < 4 /\ n' = n + 1 /\ g' = g
====
