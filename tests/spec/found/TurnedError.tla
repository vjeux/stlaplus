---- MODULE TurnedError ----
(* TLC goes through \A in the order 1, 3, 2 here, and finds that there is no s[3] before it comes to number 2, which is FALSE. *)
EXTENDS Integers, Sequences
VARIABLES n, s
Init == n = 0 /\ s = <<>>
Next == n < 90 /\ (n % 2 = 0 \/ (\E x \in 1..2 : \A j \in 1..3 : IF j = 3 /\ n = 71 THEN s[j] = 1 ELSE j # 2) \/ n % 2 = 1) /\ n' = n + 1 /\ UNCHANGED s
====
