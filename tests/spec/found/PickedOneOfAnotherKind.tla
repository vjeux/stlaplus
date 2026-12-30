---- MODULE PickedOneOfAnotherKind ----
\* What is asked for can't be a member at all.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, out
S(n) == {f \in SUBSET (0..3) : PrintT(f) /\ Cardinality({e \in f : e < 3}) = n}
Init == x = 0 /\ out = 0
Next == x < 3 /\ x' = x + 1 /\ out' = <<{1} \in S(1), IF x = 1 THEN 3 \in S(1) ELSE FALSE>>
====
