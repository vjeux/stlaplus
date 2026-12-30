---- MODULE InitialStateAsked ----
(* For the last initial states TLC has to evaluate the property itself, because the intervals are long. The property is violated by a behavior that stays in one of them. *)
\* not through the disk
EXTENDS Naturals
VARIABLE n
Init == n \in 0..5000
Next == n' = n
Spec == Init /\ [][Next]_n
P == <>(n < 3000 \/ (0..(n * 400)) = (0..1600000))
====
