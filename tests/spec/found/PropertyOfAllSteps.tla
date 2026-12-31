---- MODULE PropertyOfAllSteps ----
(* A property about <<Next>>_v needs to know whether TLC can compare all that Next gives the variables, and that is a part of the code of the actions. So it has to be known before they are written. Before, all code was written, and then once more for that. *)
EXTENDS Integers
VARIABLES n, m
\* count: all code written once more: 0 times
Next == (n < 40 /\ n' = n + 1 /\ m' = m) \/ (m < 40 /\ m' = m + 1 /\ n' = n)
Init == n = 0 /\ m = 0
Spec == Init /\ [][Next]_<<n, m>> /\ WF_<<n, m>>(Next)
Ends == <>(n = 40 /\ m = 40)
====
