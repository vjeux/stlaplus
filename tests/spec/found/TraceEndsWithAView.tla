---- MODULE TraceEndsWithAView ----
\* As TraceEndsOutsideOfAConstraint. The view doesn't name s, so it isn't the fingerprint but Inv that lists it, for a state that is new.
EXTENDS Integers, FiniteSets
VARIABLES n, s, q
Init == n = 0 /\ s = {} /\ q = [a |-> 0, b |-> 0]
Next == n < 600 /\ n' = n + 1 /\ s' = [a : {3, 4}, b : {0, 1}] \cup [a : {1, 2}, b : {0, 1}] /\ (q' = [a |-> 0, b |-> 0] \/ q' \in s')
View == <<n, q>>
Inv == Cardinality(s) < 100
Spec == Init /\ [][Next]_<<n, s, q>>
Prop == [][n < 550 \/ q'.a = 0 \/ q'.a = 2 \/ q'.zz = 1]_<<n, s, q>>
====
