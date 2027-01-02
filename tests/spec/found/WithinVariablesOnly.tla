---- MODULE WithinVariablesOnly ----
\* A refinement: the instance only puts something in place of a variable. T never reads it, S does.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, out
I == INSTANCE WithinRefined WITH v <- n + 1
J == INSTANCE WithinRefined WITH v <- 7
Prop == [][{<<I!U(j), J!U(j)>> : j \in 1..3} = {<<I!U(j), J!U(j)>> : j \in 1..3}]_n
Init == n = 0 /\ out = <<>>
Next == n < 4 /\ n' = n + 1 /\ out' = <<{<<I!U(j), J!U(j)>> : j \in 1..3, i \in 1..3}>>
====
