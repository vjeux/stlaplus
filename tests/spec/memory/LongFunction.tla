---- MODULE LongFunction ----
\* A function with 7,469 pairs that changes in each step, and one with 1,165 numbers. TLC runs this with 64 MB. What the compiler knows about a value (its type, TLC's object for it) must not need more than the value itself.
EXTENDS Integers, Sequences, FiniteSets
VARIABLES n, v0, v1
Init == n = 0 /\ v0 = [i \in 1..7469 |-> <<i, {}>>] /\ v1 = [i \in 0..1164 |-> i]
Next == n < 2895 /\ n' = n + 1 /\ v0' = [v0 EXCEPT ![1 + (n % 7469)] = <<n, {n}>>] /\ v1' = [i \in 0..1164 |-> (v1[i] + n) % 100]
Inv == n >= 0
====
