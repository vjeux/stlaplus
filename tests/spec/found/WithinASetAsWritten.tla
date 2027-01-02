---- MODULE WithinASetAsWritten ----
\* The value is a set that TLC keeps as it was written, until somebody sorts it. In the third state somebody does.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, out
U == UNION {{3, 0}, 1..2}
I == INSTANCE WithinText WITH K <- U
Init == n = 0 /\ out = <<>>
Next == n < 4 /\ n' = n + 1 /\ out' = <<{<<I!D(j), I!D(j)>> : j \in 1..3, i \in 1..3}, n = 2 /\ U = 0..3>>
====
