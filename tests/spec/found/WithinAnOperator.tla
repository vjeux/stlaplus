---- MODULE WithinAnOperator ----
\* Something else than a value stands in place: an operator, and one of them reads a variable.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, out
Plus(x) == x + 1
State(x) == x + n
A == INSTANCE WithinOperator WITH Op <- Plus
B == INSTANCE WithinOperator WITH Op <- State
Init == n = 0 /\ out = <<>>
Next == n < 4 /\ n' = n + 1 /\ out' = <<{<<A!D(j), B!D(j)>> : j \in 1..3, i \in 1..3}>>
====
