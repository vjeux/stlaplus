---- MODULE EndsInTheMiddle ----
\* not through the disk
(* An initial state is done, and then a behavior comes back to it with the last thing that violates the property. TLC ends the search at that moment. *)
EXTENDS Naturals
VARIABLES n, b
Init == n \in 0..5000 /\ b = FALSE
Next == b' = ~b /\ n' = n
Spec == Init /\ [][Next]_<<n, b>>
P == [](b => [](b \/ n < 3000))
====
