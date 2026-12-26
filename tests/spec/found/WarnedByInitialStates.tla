---- MODULE WarnedByInitialStates ----
\* warnings
(* A predicate of the property warns for an initial state far behind the first thousand. TLC does that between its reports about how many there are. *)
EXTENDS Integers, TLC
VARIABLES n, b
Init == n \in 0..3000 /\ b = 0
Next == b = 0 /\ b' = 1 /\ n' = n
Spec == Init /\ [][Next]_<<n, b>> /\ WF_<<n, b>>(Next)
P == (n = 2500 => [[i \in 1..2 |-> 0] EXCEPT ![3] = 0][1] = 0) ~> (b = 1)
====
