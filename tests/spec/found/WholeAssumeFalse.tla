---- MODULE WholeAssumeFalse ----
\* An ASSUME that is false in its last round.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, out
ASSUME \A i \in 0..2 : PrintT(<<"a", i>>) /\ i < 2
Init == x = 0 /\ out = <<>>
Next == x < 3 /\ x' = x + 1 /\ out' = <<1>>
====
