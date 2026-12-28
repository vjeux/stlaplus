---- MODULE PassedSetAndAModelValue ----
\* m1 can be compared with every set. But TLC looks for it in SUBSET N first, and there it wants to go through its members.
EXTENDS Integers, FiniteSets
CONSTANT m1
VARIABLES n, v
N == 1..2
RECURSIVE R(_, _)
R(X, k) == IF k = 0 THEN n > 4 /\ m1 \in X ELSE R(X, k - 1)
Init == n = 0 /\ v = 0
Next == n < 7 /\ n' = n + 1 /\ v' = IF R({y \in SUBSET N : Cardinality(y) < n}, n % 3) THEN 1 ELSE 2
====
