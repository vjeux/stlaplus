---- MODULE ManyFirst ----
(* There are more initial states than a place needs. A place before the first state is done would have no steps, and the search would never look for one behind it. *)
EXTENDS Integers
VARIABLES n, k
Init == n = 0 /\ k \in 1..400
Up == n < 40 /\ n' = n + 1 /\ UNCHANGED k
Back == n > 0 /\ n' = 0 /\ UNCHANGED k
Next == Up \/ Back
Spec == Init /\ [][Next]_<<n, k>> /\ WF_<<n, k>>(Next)
Prop == <>(n = 30)
====
