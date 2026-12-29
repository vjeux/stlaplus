---- MODULE WholeAssumeBodyNoBoolean ----
\* The body of a quantifier in an ASSUME is a number.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, out
ASSUME \A i \in 0..2 : IF i = 1 THEN 4 ELSE TRUE
Init == x = 0 /\ out = <<>>
Next == x < 3 /\ x' = x + 1 /\ out' = <<1>>
====
