---- MODULE LevelsWithALabel ----
(* Labels and a theorem with a proof are for SANY's own check, and the definitions around them are not. *)
EXTENDS Naturals
VARIABLE x
Init == x = 0
Up == lab :: x < 3 /\ x' = x + 1
Next == Up \/ (x = 3 /\ x' = 0)
Inv == here :: (x \in 0..3)
THEOREM Good == Inv /\ [Next]_x => Inv'
  <1>1. Inv => x < 4
  <1>2. QED BY <1>1
Same == Inv!here
====
