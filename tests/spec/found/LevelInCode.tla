---- MODULE LevelInCode ----
(* TLCGet("level") in actions, constraints, implied actions and invariants. It is the level of the present state in an action, an action constraint and an implied action, that of the next state in a constraint, an invariant and behind a prime. *)
EXTENDS Naturals, TLC
VARIABLES x, y
L == TLCGet("level")
Init == x \in 0..2 /\ y = 0
Next == \/ x' = (x + 3) % 7 /\ y' = TLCGet("level")
        \/ x' = (x * 2) % 7 /\ L % 3 # 1 /\ y' = (y + L) % 5
        \/ \E k \in 1..2 : x' = (x + k) % 7 /\ y' = (y + k * L) % 4
Bound == L < 7
Step == L + x' < 11
Inv == L <= 7 /\ (y > 3 => L > 1)
Imp == [][L <= 6 /\ TLCGet("level")' = L + 1]_<<x, y>>
====
