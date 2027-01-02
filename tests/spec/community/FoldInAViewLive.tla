---- MODULE FoldInAViewLive ----
EXTENDS Integers, FiniteSets, FiniteSetsExt
VARIABLES n, r, t
\* TLC asks the property about the next states, and then takes their fingerprints for its graph. By then their sets are listed, and the view gives another number than for the search: it ends with "Failed to recover the next state from its fingerprint".
Look == <<n, r, FoldSet(LAMBDA x, y : y + 1, 0, t)>>
Init == n = 0 /\ r = 0 /\ t = {}
Next == n' = (n + 1) % 4 /\ r' \in 0..1 /\ t' = [a : {2, 0}, b : {1}] \cup [a : {0}, b : {0, 1}]
Spec == Init /\ [][Next]_<<n, r, t>> /\ WF_<<n, r, t>>(Next)
Goal == <>[](n # 2)
====
