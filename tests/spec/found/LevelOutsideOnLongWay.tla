---- MODULE LevelOutsideOnLongWay ----
(* A state that is known already can be outside of a constraint on a longer way. Then the behavior graph has no step to it from there. The state 9 is reached in one step, and from 8 only when the level is 10. So the ring 9, 1, 2, ..., 8, 9 isn't there, and no fair behavior goes on for ever. With that step the property would be violated. *)
EXTENDS Naturals, TLC
VARIABLES x
Init == x = 0
Next == \/ x < 20 /\ x' = x + 1
        \/ x = 0 /\ x' = 9
        \/ x = 9 /\ x' = 1
Short == TLCGet("level") < 10
Spec == Init /\ [][Next]_x /\ WF_x(Next)
Stays == <>[](x >= 9)
====
