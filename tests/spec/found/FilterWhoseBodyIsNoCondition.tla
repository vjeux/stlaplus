---- MODULE FilterWhoseBodyIsNoCondition ----
\* The same for {i \in S : p}, over an interval, a list and DOMAIN of a sequence.
EXTENDS Integers, Sequences, TLC
VARIABLE x
Is(i) == IF i > 3 THEN i ELSE i >= 0
Only(S) == {i \in S : Is(i)}
Places(q) == {i \in DOMAIN q : Is(i)}
Init == x = 0
Next == x < 4 /\ x' = x + 1
Inv == PrintT(<<x, Only({x, 1}), Places(SubSeq(<<1, 2, 3, 4>>, 1, x)), Only(0..x)>>)
====
