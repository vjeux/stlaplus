---- MODULE LevelsAskedByAProperty ----
(* Nothing in here needs more than the levels, so SANY finds them out without sets. But the formula of the property has names that stand for something else where TLC comes to them: then it asks
   which parameters count for its level, and SANY's own check goes through all modules. That happens after everything was read, in the same run. *)
EXTENDS Naturals
VARIABLES p, q
Init == p = 0 /\ q = 0
Next == \/ p < 2 /\ p' = p + 1 /\ UNCHANGED q
        \/ q < 2 /\ q' = q + 1 /\ UNCHANGED p
        \/ p = 2 /\ q = 2 /\ p' = 0 /\ q' = 0
Spec == Init /\ [][Next]_<<p, q>> /\ WF_<<p, q>>(Next)
Both(a, b) == a = b
Later(P(_), n) == <>P(n)
Equal == \A n \in 0..2 : Later(LAMBDA k : Both(p, k) /\ q <= 2, n)
====
