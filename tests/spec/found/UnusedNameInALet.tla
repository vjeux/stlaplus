---- MODULE UnusedNameInALet ----
\* For TLC, all definitions of a LET count when it looks whether a definition is a constant, also those that nobody uses. So D isn't one: it's worked out again in each step, and prints each time.
EXTENDS Naturals, TLC
VARIABLE x
D == LET unused == x IN PrintT("D")
E == LET one == LET unused == x IN 1 IN PrintT("E")
F == LET one == LET unused == 2 IN 1 IN PrintT("F")
Init == x = 0
Next == x < 3 /\ x' = x + 1 /\ D /\ E /\ F
====
