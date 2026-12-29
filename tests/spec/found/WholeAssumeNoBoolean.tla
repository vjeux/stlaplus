---- MODULE WholeAssumeNoBoolean ----
\* An ASSUME that is a set.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, out
ASSUME {i \in 0..2 : i > 1}
Init == x = 0 /\ out = <<>>
Next == x < 3 /\ x' = x + 1 /\ out' = <<1>>
====
