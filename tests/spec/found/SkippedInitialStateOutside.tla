---- MODULE SkippedInitialStateOutside ----
\* As SkippedInitialStateIsListed, but TLC takes no fingerprint of the first state of each n: it is outside of the constraint. There the invariant lists the set, which is the domain of a function.
EXTENDS Integers, FiniteSets
\* compiler: -Dstla.compile.first=400
VARIABLES n, s, q
Init == n \in 0..200 /\ s = [x \in [a : {3, 4}, b : {0, 1}] \cup [a : {1, 2}, b : {0, 1}] |-> 0] /\ (q = [a |-> 0, b |-> 0] \/ q \in DOMAIN s)
Next == FALSE /\ UNCHANGED <<n, s, q>>
Con == q.a # 0
Inv == Cardinality(DOMAIN s) = 8
====
