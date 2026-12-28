---- MODULE PassedSetIntoAState ----
\* What comes out is such a set again, and a variable gets it. There TLC has listed it, for the fingerprint.
EXTENDS Integers, FiniteSets
VARIABLES n, v, w
N == 1..2
RECURSIVE R(_, _)
R(X, k) == IF k = 0 THEN X ELSE R({y \in X \cup {<<k, k>>} : y[1] # 3 - k}, k - 1)
Init == n = 0 /\ v = {} /\ w = 0
Next == n < 7 /\ n' = n + 1 /\ v' = R({y \in N \X N : y[2] <= n}, n % 3) /\ w' = Cardinality(v)
====
