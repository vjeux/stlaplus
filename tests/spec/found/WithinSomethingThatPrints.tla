---- MODULE WithinSomethingThatPrints ----
\* What stands in place prints each time that somebody asks for it.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, out
I(x) == INSTANCE WithinOne WITH K <- Print(<<"in place", x>>, x)
J == INSTANCE WithinOne WITH K <- Print("once", 3)
Init == n = 0 /\ out = <<>>
Next == n < 4 /\ n' = n + 1 /\ out' = <<<<I(1)!D(1), I(1)!D(1), I(2)!D(1), J!D(1), J!D(1)>>>>
====
