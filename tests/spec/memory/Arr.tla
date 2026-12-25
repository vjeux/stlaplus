---- MODULE Arr ----
EXTENDS Naturals
VARIABLES n, k, f
Init == n = 0 /\ k = 0 /\ f = [i \in 0..60 |-> i]
Next == \/ n < 300 /\ n' = n + 1 /\ UNCHANGED k /\ f' = [i \in 0..60 |-> (f[(i * 7 + n) % 61] + f[(i + n) % 61]) % 100]
        \/ k < 100 /\ k' = k + 1 /\ UNCHANGED <<n, f>>
====
