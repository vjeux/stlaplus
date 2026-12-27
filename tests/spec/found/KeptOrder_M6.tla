---- MODULE KeptOrder_M6 ----
(* Which next state a temporal property fails for first depends on how much room the worker has made for them. *)
EXTENDS Integers, Sequences, TLC
VARIABLES n, v, o
Init == n = 0 /\ v = {1} /\ o = 0
Next == n < 10 /\ n' = n + 1 /\ v' \in {{2}, v} /\ o' \in 1..4
Spec == Init /\ [][Next]_<<n, v, o>>
Prop == <>(n % 3 = 2 => Len(v) = 2)
====
