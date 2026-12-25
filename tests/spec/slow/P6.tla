---- MODULE P6 ----
EXTENDS Integers, Sequences, FiniteSets
VARIABLES n, z, v0
Init == n = 0 /\ z = 0 /\ v0 = [i \in 0..936 |-> 0]
Next == (n < 949 /\ n' = n + 1 /\ z' = z /\ v0' = [v0 EXCEPT ![n % 936] = n]) \/ (z < 9 /\ z' = z + 1 /\ UNCHANGED <<n, v0>>)
Inv == n >= 0 /\ v0[936] = 0
====
