---- MODULE WarnedByViewInGraph ----
\* warnings
(* A view warns for one state. TLC takes the fingerprint of a next state once more for each way in which the properties can be wrong. *)
EXTENDS Integers, TLC
VARIABLES n, b
Init == n = 0 /\ b = 0
Next == n < 12 /\ n' = n + 1 /\ b' \in 0..1
V == <<n, IF n = 7 /\ b = 1 THEN [[i \in 1..2 |-> 0] EXCEPT ![3] = 0] ELSE b, b>>
Spec == Init /\ [][Next]_<<n, b>> /\ WF_<<n, b>>(Next)
P == []<>(n = 12) \/ <>[](b = 1)
Q == <>[](n > 3) /\ []<>(n > 2)
Say == PrintT(<<n, b>>)
====
