---- MODULE Arm ----
EXTENDS Naturals
VARIABLES n, k, f
Init == n = 0 /\ k = 0 /\ f = [i \in 0..60 |-> i]
A(a) == n < 120 /\ n' = n + 1 /\ UNCHANGED k /\ f' = [i \in 0..60 |-> (f[(i * a + n) % 61] + f[(i + n * a) % 61]) % 100]
Next == (\E a \in 0..59 : n % 60 = a /\ A(a)) \/ (k < 400 /\ k' = k + 1 /\ UNCHANGED <<n, f>>)
====
