---- MODULE LevelInArgument ----
(* TLC keeps the value of an argument for the next one who asks about a state with the same values. The level doesn't count for that: in a step that changes nothing, l' has the value of l. *)
EXTENDS Naturals, TLC
VARIABLES x
Init == x = 0
Next == x' \in {(x + 1) % 6, x}
P(l) == [](x = 5 => l >= 6)
Kept == P(TLCGet("level"))
Again == [][LET l == TLCGet("level") IN l' = l + 1 \/ x' = x]_<<x, TLCGet("level")>>
====
