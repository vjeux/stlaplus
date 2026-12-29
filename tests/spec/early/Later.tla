---- MODULE Later ----
(* There is a loop from the start, but it goes through Back, so it is no counterexample. The first one that is comes with Round, behind both places to which the search could go back. So it must not go there: TLC would say that it has checked, and find nothing. *)
EXTENDS Integers
VARIABLE n
Init == n = 0
Up == n < 3000 /\ n' = n + 1
Back == n \in 1..100 /\ n' = 0
Round == n > 300 /\ n' = 250
Next == Up \/ Back \/ Round
Spec == Init /\ [][Next]_n /\ WF_n(Next)
Prop == []<><<Back>>_n
====
