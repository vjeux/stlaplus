---- MODULE HeldUnderEnabled ----
(* No step can leave x as it is and change it. So ENABLED is false, and the property is violated by a behavior that stays where x is 250 or more. TLC has looked at the first states itself, there nothing is wrong. *)
EXTENDS Naturals
VARIABLE x
Init == x = 0
Up == x' = (x + 1) % 500
Next == Up
Spec == Init /\ [][Next]_x
P == []<>(x < 250 \/ ENABLED (UNCHANGED x /\ Up))
====
