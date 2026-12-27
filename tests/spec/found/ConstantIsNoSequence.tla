---- MODULE ConstantIsNoSequence ----
EXTENDS Integers, Sequences, TLC
CONSTANT KC
Kd == [a \in {}, b \in {1} |-> 1]
VARIABLES n, o
Init == n = 0 /\ o = 0
Next == n < 14 /\ n' = n + 1 /\ o' = (IF n = 3 THEN KC ELSE 0)
Inv == n > 5 => (<<KC>>[1] \in Seq(Nat) \/ TRUE)
====
