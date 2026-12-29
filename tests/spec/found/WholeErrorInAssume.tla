---- MODULE WholeErrorInAssume ----
\* A division by zero in an ASSUME, after two rounds.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, out
ASSUME \A i \in 0..2 : PrintT(<<"a", i>>) /\ 1 \div (2 - i) >= 0
Init == x = 0 /\ out = <<>>
Next == x < 3 /\ x' = x + 1 /\ out' = <<1>>
====
