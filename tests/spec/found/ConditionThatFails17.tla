---- MODULE ConditionThatFails17 ----
\* A condition of which some parts only have to be looked up and others are worked out: the first one that is neither TRUE nor FALSE is the one that TLC names, with the expression that it stands in.
EXTENDS Integers, Sequences, TLC
VARIABLES n, out
F(p) == LET q == [b |-> p, c |-> 1, s |-> <<p, 3>>] IN IF IF p = 2 /\ p THEN TRUE ELSE FALSE THEN 1 ELSE 2
Init == n = 1 /\ out = 0
Next == n < 5 /\ n' = n + 1 /\ out' = F(n)
====
