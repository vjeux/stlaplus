---- MODULE TypedUnsorted ----
\* Nobody has sorted {y, k} when TLC looks for x in it, so it compares x with A_1 first, and fails. In the sorted set it would look at k first, and then only behind it.
EXTENDS Integers, FiniteSets, TLC
CONSTANTS A_1, k, B_1
VARIABLES n, x, y
Init == n = 0 /\ x = B_1 /\ y = A_1
Next == n < 9 /\ n' = n + 1 /\ UNCHANGED <<x, y>>
Inv == n < 6 \/ x \notin {y, k}
====
