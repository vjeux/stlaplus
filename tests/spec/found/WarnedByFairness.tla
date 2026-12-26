---- MODULE WarnedByFairness ----
\* warnings
(* As WarnedTwice, but only the first state warns. The second warning was missing. *)
EXTENDS Integers, TLC
VARIABLES n, a
Init == n = 0 /\ a = 2
A == n' = n + 1 /\ a' = 0 /\ (UNCHANGED a \/ TRUE)
Next == n < 3 /\ A
Spec == Init /\ [][Next]_<<n, a>> /\ WF_<<n, a>>(Next)
P == <>(n = 1)
====
