---- MODULE HeardInARecursiveOperatorOfALet ----
\* A LET has an operator that calls itself, and prints at its end.
EXTENDS Integers, Sequences, FiniteSets, TLC
D(k) == LET RECURSIVE Down(_)
            Down(i) == IF i = 0 THEN Print("down", 0) ELSE Down(i - 1) IN Down(k) + Cardinality({i \in 1..5 : i # k})
VARIABLES n, out
Init == n = 0 /\ out = <<>>
Next == /\ n < 5 /\ n' = n + 1
        /\ out' = <<D(1), D(1), D(2)>>
====
