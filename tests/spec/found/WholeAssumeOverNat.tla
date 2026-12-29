---- MODULE WholeAssumeOverNat ----
\* An ASSUME that can't be listed.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, out
ASSUME \E i \in Nat : PrintT(i) /\ i > 3
Init == x = 0 /\ out = <<>>
Next == x < 3 /\ x' = x + 1 /\ out' = <<1>>
====
