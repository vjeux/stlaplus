---- MODULE WarnedByLateNode ----
\* warnings
(* The step from n = 2 warns, and nothing else evaluates that. In this state the property begins to wait for n = 5, and the state itself comes next: so it gets a node of the tableau after it was done, and TLC makes its next states again. The second warning was missing. *)
EXTENDS Integers, TLC
VARIABLES n
Init == n = 0
Step(m) == n = m /\ n' = m + 1
Next == \/ \E m \in {0, 1, 3, 4} : Step(m)
        \/ Step(2) /\ [[i \in 1..2 |-> 0] EXCEPT ![3] = 0][1] = 0
Spec == Init /\ [][Next]_n /\ WF_n(n < 5 /\ n' = n + 1)
P == (n = 2) ~> (n = 5)
Say == PrintT(n)
====
