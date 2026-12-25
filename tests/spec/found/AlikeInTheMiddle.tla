---- MODULE AlikeInTheMiddle ----
(* The view hides h. After 30, a behavior comes to states that are done, but with another h, and from there to a state that the search has not found. So TLC has to put 30 into its graph itself. Its set of next states is
   larger there, because 0 has many. *)
EXTENDS Naturals
VARIABLES n, h
Init == n = 0 /\ h = 0
Next == \/ n = 0 /\ n' \in 1..12 /\ h' = 0
        \/ n \in 1..12 /\ h = 0 /\ n' = 30 /\ h' = 0
        \/ n = 30 /\ n' \in {2, 3, 5, 7, 8, 11} /\ h' = 1
        \/ n \in 1..12 /\ h = 1 /\ n' = 99 /\ h' = 0
Spec == Init /\ [][Next]_<<n, h>>
View == n
P == (n = 30) ~> (n = 77)
====
