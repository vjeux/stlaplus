---- MODULE WithSelections ----
\* SelectSeq, a function, CHOOSE, a filter and a record inside of an instance, all with what stands in place of its names.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, y, out
J(p) == INSTANCE WithSelectionsIn WITH k <- 2, v <- p
Ask(q) == <<J(q)!S(<<1, 2, 3, 4>>), J(y)!S2(<<1, 2, 3, 4>>), J(q)!F, J(q + 1)!C, J(1)!M(q), J(q)!R, [J(q)!R EXCEPT !.a = @ + 1]>>
Init == x = 0 /\ y = 2 /\ out = <<>>
Next == x < 4 /\ x' = x + 1 /\ y' = (y + x) % 5 /\ out' = Ask(x)
====
