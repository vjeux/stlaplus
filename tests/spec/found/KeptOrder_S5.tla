---- MODULE KeptOrder_S5 ----
(* Which next state a temporal property fails for first depends on how much room the worker has made for them. *)
EXTENDS Integers, TLC
VARIABLES n, v, o
Init == n = 0 /\ v = 1 /\ o = 0
Next == n < 5 /\ n' = n + 1 /\ v' \in {3, v} /\ o' = 0
Spec == Init /\ [][Next]_<<n, v, o>> /\ WF_<<n, v, o>>(Next)
Out == n # 3
Prop == <>(n = 2 => v = "a")
====
