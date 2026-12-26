---- MODULE WarnedByViewOfInitialState ----
\* warnings
(* A view warns for one initial state, far behind those that TLC does before there is code. For the behavior graph, TLC takes the fingerprint of a state once more when it is done: there the second warning comes. *)
EXTENDS Integers, TLC
VARIABLES n, b
Init == n \in 0..60 /\ b = 0
Next == b = 0 /\ b' = 1 /\ n' = n
V == <<n, IF n = 30 /\ b = 0 THEN [[i \in 1..2 |-> 0] EXCEPT ![3] = 0] ELSE b, b>>
Spec == Init /\ [][Next]_<<n, b>> /\ WF_<<n, b>>(Next)
P == []<>(b = 1)
Say == n % 10 = 5 => PrintT(<<n, b>>)
====
