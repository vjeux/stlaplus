---- MODULE LevelTooHigh ----
(* An invariant that only the level violates, in a state whose values are as good as those of all others. *)
EXTENDS Naturals, TLC
VARIABLES x, y
Init == x = 0 /\ y = 0
Next == (x' = (x + 1) % 9 /\ y' = y) \/ (x < 4 /\ x' = x + 5 /\ y' = 1 - y)
MaxDiameter == TLCGet("level") < 8
====
