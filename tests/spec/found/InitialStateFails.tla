---- MODULE InitialStateFails ----
(* The property can't be evaluated in one of the last initial states. TLC stops there, and says how many it had computed. *)
EXTENDS Naturals
VARIABLE n
Init == n \in 0..5000
Next == n' = n
Spec == Init /\ [][Next]_n
P == <>(IF n < 3000 THEN n >= 0 ELSE <<1>>[n] = 1)
====
