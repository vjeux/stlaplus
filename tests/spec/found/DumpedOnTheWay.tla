---- MODULE DumpedOnTheWay ----
\* With -dump TLC writes each new state, and to write {1} \X {} it lists the set. So the error about it, in the step after that, has another text than without -dump: TLC compares "a" with 1 then, and not 1 with "a".
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, f
Init == n = 0 /\ f = {1} \X {}
Next == n < 9 /\ n' = n + 1 /\ (n < 7 \/ <<"a", 1>> \in f) /\ f' = {1} \X {}
====
