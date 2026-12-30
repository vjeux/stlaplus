---- MODULE PickedInTheNextState ----
\* The condition asks for the variable of the instance in the next state, through a definition.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, out
J(p) == INSTANCE PickedStep WITH k <- p, v <- x, o <- out
Init == x = 0 /\ out = 0
Next == J(1)!Step
====
