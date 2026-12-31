---- MODULE LoopWhoseBodyIsNoCondition ----
\* For each member that is asked for, the body has to be TRUE or FALSE. TLC only gets to a member if nothing before has decided it, and its text for \A isn't the one for a filter.
EXTENDS Integers, Sequences, TLC
VARIABLE x
Q == <<2, 1, 0>>
Is(i) == IF i > 2 THEN i ELSE i >= 0
All(q) == \A i \in DOMAIN q : Is(i)
Some(q) == \E i \in DOMAIN q : Is(i)
Init == x = 0
Next == x < 4 /\ x' = x + 1
Inv == PrintT(<<x, Some(Q)>>) /\ (x < 3 \/ All(Q))
====
