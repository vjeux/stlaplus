---- MODULE LimitInAnInvariant ----
\* The same in an invariant: another exit code.
\* options: -maxSetSize 20000
EXTENDS Integers, FiniteSets, Sequences
VARIABLES n, a
Init == n = 0 /\ a = 0
Next == n < 500 /\ n' = n + 1 /\ a' = 0
Inv == n < 500 \/ Cardinality({x \in 0..(n + 19500) : x % 7 # 9}) > 5
====
