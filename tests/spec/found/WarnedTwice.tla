---- MODULE WarnedTwice ----
\* warnings
(* TLC prints its first warning twice, because the first time there is another line behind it. Here both come from ENABLED in the fairness condition, for the same state: once for each next state. The compiler evaluated it once for a state, so the second one came with a later state. *)
EXTENDS Integers, TLC
VARIABLES n, b
Init == n = 0 /\ b = 0
Next == n < 2 /\ n' = n + 1 /\ b' = 1 - b
Spec == Init /\ [][Next]_<<n, b>> /\ WF_b(b' = 1 /\ (UNCHANGED b \/ TRUE) /\ UNCHANGED n)
P == <>(n > 1)
Say == PrintT(n)
====
