---- MODULE NeverSorted ----
(* Nobody sorts the argument here: to read a field sorts nothing. So the error in state 49 shows it as it was written. *)
EXTENDS Integers, TLC
Order == [a |-> 0, b |-> 0]
VARIABLES n, p
Init == n = 0 /\ p = 0
Act(q) == n < 60 /\ n # 49 /\ n' = n + 1 /\ p' = q.a + q.b
Look(q) == n = 49 /\ n' = n + 1 /\ p' = (q = n)
Next == \E r \in {[b |-> 1, a |-> 2]} : Act(r) \/ Look(r)
====
