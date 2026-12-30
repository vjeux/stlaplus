---- MODULE PickedOneNoBoolean ----
\* The condition is a number for the member that somebody asks for.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, out
S(n) == {m \in Nat : IF m = n THEN m ELSE \E k \in 0..1 : m > n + k}
Init == x = 0 /\ out = 0
Next == x < 3 /\ x' = x + 1 /\ out' = <<4 \in S(3), 5 \in S(3), IF x = 1 THEN 3 \in S(3) ELSE FALSE>>
====
