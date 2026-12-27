---- MODULE LostBehindError ----
(* Behind the state with the error, one that is done long ago comes again with another promise. There the property is lost for good, and TLC says so as well. *)
EXTENDS Integers, Sequences, TLC
VARIABLES n, q
vars == <<n, q>>
Init == n = 0 /\ q = <<1>>
Up == n < 40 /\ n' = n + 1 /\ q' = <<n>>
Back == n = 10 /\ n' = 3 /\ q' = <<2>>
Next == Up \/ Back
Spec == Init /\ [][Next]_vars
Inv == n # 11
Live == []((n = 10) => [](n # 5))
====
