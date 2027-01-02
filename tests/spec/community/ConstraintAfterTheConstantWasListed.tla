---- MODULE ConstraintAfterTheConstantWasListed ----
\* As LeadsToAfterTheConstantWasListed, but the constraint asks the fold: when TLC makes the next states again, one that was inside of the constraint is outside of it, or the other way round.
EXTENDS Integers, FiniteSetsExt
D == [a : {2, 0}, b : {1}] \cup [a : {0}, b : {0, 1}]
VARIABLES n, o
Init == n = 0 /\ o \in 0..1
Next == n' = (n + 1) % 4 /\ o' = 1 - o /\ (n = 3 => D = D)
Con == n = 1 => FoldSet(LAMBDA x, k : k + 1, 0, D) = 4
Spec == Init /\ [][Next]_<<n, o>> /\ WF_<<n, o>>(Next)
Prop == (n = 2) ~> (n = 1 /\ o = 0)
====
