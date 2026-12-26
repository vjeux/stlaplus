---- MODULE PrintsInTwoInvariants ----
(* Two invariants use the same operator, which prints. The second one does not mention b, and most steps only change b: it was taken for harmless, because its operator had been seen before, and left out in most states. *)
EXTENDS Integers, TLC
VARIABLES n, b
Init == n = 0 /\ b = 0
Next == \/ b < 600 /\ b' = b + 1 /\ n' = n
        \/ b = 600 /\ n < 2 /\ b' = 0 /\ n' = n + 1
Say == PrintT(<<"n", n>>)
I1 == b = 5000 => Say
I2 == Say /\ n < 100
====
