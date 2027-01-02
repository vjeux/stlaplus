---- MODULE EarlyInAnInstance ----
\* Definitions of an instance with a parameter never get a value: TLC works them out each time.
EXTENDS Integers, Sequences, FiniteSets, TLC
I == INSTANCE EarlyInst WITH K <- {3, 1, 2}
A == <<{I!D(j) : i \in 1..900, j \in 1..2}, I!Text>>
B == <<I!D(1), A, I!Text>>
VARIABLES n, out
Init == n = 0 /\ out = <<>>
Next == /\ n < 3 /\ n' = n + 1
        /\ out' = <<A, B, I!D(1)>>
        /\ PrintT(out')
====
