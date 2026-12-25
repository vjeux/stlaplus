---- MODULE Exc ----
EXTENDS Integers
CONSTANT K
VARIABLES n, f
Init == n = 0 /\ f = [i \in 0..K |-> 0]
Next == n < 1500 /\ n' = n + 1 /\ f' = [f EXCEPT ![n % K] = n]
====
