---- MODULE FoldInAViewMissed ----
EXTENDS Integers, FiniteSets, FiniteSetsExt
VARIABLES n, r, t
\* The state for k = 1 has a member on both sides of its \cup. Listed for the property, it has the view of the first state, and TLC finds a behavior that violates the property.
Look == <<FoldSet(LAMBDA x, y : y + x.b, 0, t)>>
At(k) == CASE k = 0 -> {[a |-> 0, b |-> 1]} [] k = 1 -> [a : {0}, b : {1}] \cup [a : {0}, b : {1}] [] k = 2 -> {[a |-> 0, b |-> 0], [a |-> 0, b |-> 1], [a |-> 2, b |-> 1]} [] k = 3 -> {[a |-> 0, b |-> 0], [a |-> 0, b |-> 1]}
Steps == {<<0, 1>>, <<1, 0>>, <<1, 2>>, <<2, 3>>, <<3, 0>>}
Init == n = 0 /\ r = 0 /\ t = {[a |-> 0, b |-> 1]}
Next == \E x \in Steps : x[1] = n /\ n' = x[2] /\ r' \in 0..1 /\ t' = At(x[2]) \cup {}
Spec == Init /\ [][Next]_<<n, r, t>> /\ WF_<<n, r, t>>(Next)
Goal == <>[](r = 1) \/ []<>(r = 1)
====
