---- MODULE PickedInAnAction ----
\* In an action of an instance, TLC works out what stands in place of a constant each time that somebody asks for it: twice for each member here.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, out
J(p) == INSTANCE PickedAct WITH k <- Print(<<"k", p>>, p), v <- x, o <- out
Init == x = 0 /\ out = 0
Next == J(2)!Step
====
