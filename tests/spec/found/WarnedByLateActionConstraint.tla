---- MODULE WarnedByLateActionConstraint ----
\* warnings
(* The same with a constraint for steps. *)
EXTENDS Integers, TLC
VARIABLES n
Init == n = 0
Next == n < 5 /\ n' = n + 1
Spec == Init /\ [][Next]_n /\ WF_n(Next)
C == n # 2 \/ [[i \in 1..2 |-> 0] EXCEPT ![3] = 0][1] = 0
P == (n = 2) ~> (n = 5)
Say == PrintT(n)
====
