---- MODULE GrowsFarther ----
\* long states
EXTENDS Integers, Sequences, FiniteSets
VARIABLES n, v0, v1
Init == n = 0 /\ v0 = [i \in 0..2666 |-> 0] /\ v1 = <<>>
Next == n < 8180 /\ n' = n + 1 /\ v0' = [v0 EXCEPT ![n % 2666] = n] /\ v1' = Append(v1, n % 5)
Inv == n >= 0 /\ v0[2666] = 0 /\ Len(v1) = n
====
