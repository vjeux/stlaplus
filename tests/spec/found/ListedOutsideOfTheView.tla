---- MODULE ListedOutsideOfTheView ----
EXTENDS Integers, FiniteSets
VARIABLES n, o
K == UNION {SUBSET {1, 2}, SUBSET {2, 3}}
A == ~(n % 8 = 7) /\ n < 60 /\ n' = n + 1 /\ (IF n = 16 THEN o' = K ELSE o' = 0)
B == n % 8 = 7 /\ n < 60 /\ n' = n + 1 /\ o' \in [{1} -> K]
Init == n = 0 /\ o = 0
Next == B \/ A
Vw == <<n, IF n = 17 THEN 0 ELSE o>>
====
