---- MODULE WithinWhileAConstantIsWorkedOut ----
\* All of it in a constant, and the instance puts the value of another constant in place.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, out
C == Cardinality({3, 1, 4})
A == INSTANCE WithinOne WITH K <- 2
B == INSTANCE WithinOne WITH K <- C
All == {<<A!D(j), B!D(j), A!E(j), B!E(j)>> : i \in 1..300, j \in 1..3}
Init == n = 0 /\ out = <<>>
Next == n < 4 /\ n' = n + 1 /\ out' = <<All, A!D(1), B!D(1)>>
====
