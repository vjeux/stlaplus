---- MODULE UnchangedInEnabledValues ----
\* The same, with the values in the states.
EXTENDS Integers
VARIABLES v, w, out
J == INSTANCE UnchangedInst WITH v <- w, w <- v
Init == v = 5 /\ w = 2 /\ out = <<>>
Next == out = <<>> /\ UNCHANGED <<v, w>> /\ out' = <<J!E(0), J!G(0)>>

====
