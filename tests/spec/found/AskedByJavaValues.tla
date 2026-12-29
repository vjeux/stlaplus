---- MODULE AskedByJavaValues ----
\* The same with a definition instead of the LAMBDA, with primes, and for other operators in Java. The values stand in the states.
EXTENDS Integers, Sequences, TLC, Bags
VARIABLES v, w, n, out
J == INSTANCE AskedByJavaInst WITH v <- w, w <- v
Init == v \in {5, 1} /\ w \in {2, 0} /\ n = 0 /\ out = TRUE
Next == n < 60 /\ n' = n + 1 /\ v' = (v + 1) % 6 /\ w' = (w + v) % 6 /\ out' = <<J!E(n % 6, w), J!P(n % 6, w), J!P(w, v), J!T(n % 6, w), J!T(v, n % 6), J!B(n % 6, w), J!D(n % 6, w), J!D(v, 5)>>
====
