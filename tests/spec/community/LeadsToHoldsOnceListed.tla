---- MODULE LeadsToHoldsOnceListed ----
\* As LeadsToAfterTheConstantWasListed, the other way round: the later answer makes the property hold, and here it was reported as violated.
EXTENDS Integers, FiniteSetsExt
D == [a : {2, 0}, b : {1}] \cup [a : {0}, b : {0, 1}]
VARIABLE n
Init == n = 0
Next == n' = (n + 1) % 4 /\ (n = 3 => D = D)
Spec == Init /\ [][Next]_n /\ WF_n(Next)
Prop == (n = 2) ~> (n = 1 /\ FoldSet(LAMBDA x, k : k + 1, 0, D) = 3)
====
