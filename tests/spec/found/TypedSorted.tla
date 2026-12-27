---- MODULE TypedSorted ----
\* TLC never compares A_2 with B_1 when it sorts {A_1, m, B_1, A_2}: m stands between them. But when it sorts the union with {k}, it takes the members in order, and then it does.
EXTENDS Integers, FiniteSets
CONSTANTS A_1, A_2, m, B_1, k
VARIABLES n, s
Init == n = 0 /\ s = {A_1, m, B_1, A_2}
Next == n < 9 /\ n' = n + 1 /\ s' = IF n = 6 THEN s \cup {k} ELSE s
Inv == Cardinality(s) < 9
====
