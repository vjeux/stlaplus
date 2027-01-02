---- MODULE FoldBehindAView ----
EXTENDS Integers, FiniteSets, FiniteSetsExt
VARIABLES n, t
\* The view leaves `t` out, so its fingerprint doesn't list the set. The property finds two members in it, until something has listed it: then there is one.
Look == n
Init == n = 0 /\ t = {}
Next == \/ n' = 0 /\ t' = {}
        \/ n = 0 /\ n' = 1 /\ t' = [a : {0}, b : {1}] \cup [a : {0}, b : {1}]
Spec == Init /\ [][Next]_<<n, t>> /\ WF_<<n, t>>(Next)
Goal == <>(FoldSet(LAMBDA x, y : y + 1, 0, t) = 2)
====
