---- MODULE FirstStatesThatComeAgain ----
(* 20,000 initial states of one word, and each of them comes twice, the second time after all others. The table has the states themselves then, and grows several times on the way. If one of them doesn't stand where the search looks for it after that, it counts twice. The states of the search come back to them, too. *)
EXTENDS Integers
VARIABLES a, b, c
Init == \E again \in 0..1 : a \in 0..99 /\ b \in 0..99 /\ c \in 0..1
Next == a' = (a + 1) % 100 /\ b' = b /\ c' \in 0..1
Fine == a + b < 199
====
