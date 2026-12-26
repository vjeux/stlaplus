---- MODULE TurnedSelf ----
(* The same as TurnedError with an operator that uses itself: TLC goes through \A in the order 1, 3, 2, and finds that there is no s[3] before it comes to number 2, which is FALSE. *)
EXTENDS Integers, Sequences
VARIABLES n, s
RECURSIVE R(_)
R(k) == IF k = 0 THEN TRUE ELSE (\A j \in 1..3 : IF j = 3 /\ n = 71 THEN s[j] = 1 ELSE j # 2) /\ R(k - 1)
Init == n = 0 /\ s = <<>>
Next == n < 90 /\ (n % 2 = 0 \/ R(1) \/ n % 2 = 1) /\ n' = n + 1 /\ UNCHANGED s
====
