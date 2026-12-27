---- MODULE FunctionOnKeptSet ----
EXTENDS Integers, FiniteSets, FiniteSetsExt
VARIABLES n, a, x
Init == n = 0 /\ a = 0 /\ x = {}
Next == n < 60 /\ n' = n + 1 /\ a' = (a + 1) % 4 /\ x' = FlattenSet({0..a, {n % 7}})
Inv == n > 0 => [z \in x |-> n] # <<>>
====
