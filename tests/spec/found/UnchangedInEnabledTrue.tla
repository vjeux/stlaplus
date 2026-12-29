---- MODULE UnchangedInEnabledTrue ----
\* An instance exchanges two variables. Whether E is enabled depends on which of them S reads in the next state: it is a variable of the instance's own.
EXTENDS Integers
VARIABLES v, w, out
J == INSTANCE UnchangedInst WITH v <- w, w <- v
Init == v = 5 /\ w = 2 /\ out = <<>>
Next == out = <<>> /\ UNCHANGED <<v, w>> /\ out' = <<J!E(0), J!G(0)>>
Inv == out = <<>> \/ out[1]
====
