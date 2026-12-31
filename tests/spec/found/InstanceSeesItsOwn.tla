---- MODULE InstanceSeesItsOwn ----
\* A definition with four arguments in an instance: its body sees what stands in place of the constant and the variable, and an argument means what it means at the call, although the body has a name of its own with the same text.
EXTENDS Integers, Sequences
VARIABLES n, out
P(k) == INSTANCE InstanceSeesItsOwna WITH K <- k, v <- n
Init == n = 0 /\ out = 0
Next == n < 5 /\ n' = n + 1 /\ out' = P(3)!All(n) + P(6)!Four(n, n + 1, 2, 4)
====
