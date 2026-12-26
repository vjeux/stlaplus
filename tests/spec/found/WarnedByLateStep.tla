---- MODULE WarnedByLateStep ----
\* warnings
(* As WarnedByLateNode, with the warning of UNCHANGED, which says two things: the variable, and the place. *)
EXTENDS Integers, TLC
VARIABLES n, a
Init == n = 0 /\ a = 0
Step(m) == n = m /\ n' = m + 1
Next == \/ \E m \in {0, 1, 3, 4} : Step(m) /\ a' = a
        \/ n = 2 /\ a' = 1 /\ (UNCHANGED a \/ TRUE) /\ n' = 3
Spec == Init /\ [][Next]_<<n, a>> /\ WF_<<n, a>>(n < 5 /\ n' = n + 1 /\ a' \in {0, 1} /\ (n = 2 \/ a' = a) /\ (n # 2 \/ a' = 1))
P == (n = 2) ~> (n = 5)
Say == PrintT(n)
====
