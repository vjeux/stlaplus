---- MODULE KeptInAViewV1 ----
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, b
Init == n = 0 /\ b = 0
Next == n < 6 /\ n' = n + 1 /\ b' = n % 2
Q == (LET f == [x \in {}, y \in {1} |-> 1] IN (Cardinality({Tail(<<1, f>>)[1]}) = 1) => ((b = 1 => (Len(f) = 2 \/ TRUE)) \/ TRUE))
X == <<n, b, Q>>
====
