---- MODULE WholeRing ----
\* The counterexample needs the whole ring: each of its steps and states has only a part of what is asked for, and the last state of the ring is the one where the search comes back.
EXTENDS Naturals
VARIABLE x
Init == x = 5
Next == x' = (x + 1) % 6
Spec == Init /\ [][Next]_x /\ WF_x(Next)
One == ~([]<>(x = 0) /\ []<>(x = 2) /\ []<>(x = 4) /\ []<><<x' = 1>>_x /\ []<><<x' = 5>>_x)
Two == []<>(x = 3)
====
