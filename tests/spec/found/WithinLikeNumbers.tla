---- MODULE WithinLikeNumbers ----
\* What stands in place are values that are equal in TLA+ and not the same: a sequence and a function.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, out
I(x) == INSTANCE WithinText3 WITH K <- x
Init == n = 0 /\ out = <<>>
Next == n < 4 /\ n' = n + 1 /\ out' = <<<<I(<<5, 5>>)!D(1), I([i \in 1..2 |-> 5])!D(1), I(<<5, 5>>)!D(1), I([i \in {2, 1} |-> 5])!D(1)>>>>
====
