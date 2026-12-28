---- MODULE PassedSetOfTwoKinds ----
\* Two sets whose members can't be compared come together on the way. TLC only notices that if somebody lists the union, as in the last state.
EXTENDS Integers, FiniteSets
VARIABLES n, v
N == 1..2
RECURSIVE R(_, _)
R(X, k) == IF k = 0 THEN IF n > 4 THEN Cardinality(X) ELSE IF <<1, 2>> \in X THEN 1 ELSE 0 ELSE R(X \cup {y \in {"a", "b"} \X N : y[2] = k}, k - 1)
Init == n = 0 /\ v = 0
Next == n < 6 /\ n' = n + 1 /\ v' = R({y \in N \X N : y[1] < 3}, n % 3)
====
