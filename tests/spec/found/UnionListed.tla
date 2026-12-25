---- MODULE UnionListed ----
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, x
S == (SUBSET {1}) \cup (SUBSET {2})
Init == n = 0 /\ x = {}
Next == n < 60 /\ n' = n + 1 /\ x' \in S /\ (n # 40 \/ S # {{}})
====
