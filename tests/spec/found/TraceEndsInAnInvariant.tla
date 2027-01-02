---- MODULE TraceEndsInAnInvariant ----
\* As TraceWithAViewBeforeTheEnd, but it is an invariant that fails. The trace was right here. But TLC evaluates the last step once more for the call stack, and -dump writes the new state that it comes to first: that was another one.
EXTENDS Integers, FiniteSets
VARIABLES n, s, q
Init == n = 0 /\ s = {} /\ q = [a |-> 0, b |-> 0]
Next == n < 600 /\ n' = n + 1 /\ s' = [a : {3, 4}, b : {0, 1}] \cup [a : {1, 2}, b : {0, 1}] /\ (q' = [a |-> 0, b |-> 0] \/ q' \in s)
View == <<n, q>>
Inv == Cardinality(s) < 100
Bad == n < 550 \/ q.a = 0 \/ q.a = 2 \/ q.zz = 1
====
