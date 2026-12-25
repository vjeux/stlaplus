---- MODULE UnionCounted ----
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, x
S == UNION {SUBSET {1}, SUBSET {2}}
Init == n = 0 /\ x = {}
Next == n < 60 /\ n' = n + 1 /\ x' \in S /\ (n # 40 \/ Cardinality(S) = 3)
====
