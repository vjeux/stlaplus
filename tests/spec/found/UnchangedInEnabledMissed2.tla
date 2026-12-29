---- MODULE UnchangedInEnabledMissed2 ----
\* The same for the action that isn't enabled.
EXTENDS Integers
VARIABLES v, w, out
J == INSTANCE UnchangedInst WITH v <- w, w <- v
Init == v = 5 /\ w = 2 /\ out = <<>>
Next == out = <<>> /\ UNCHANGED <<v, w>> /\ out' = <<J!E(0), J!G(0)>>
Inv == out = <<>> \/ out[2]
====
