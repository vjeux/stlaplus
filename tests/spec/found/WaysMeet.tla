---- MODULE WaysMeet ----
(* In Init, one way gives g a value and the other one h. What comes behind it gives each of them all of its other values, where it has none yet. The analysis has to see that: else it finds that g is 5 and h is 7, and the code can't make the other
   initial states. In Next, the same for g' and h'. *)
EXTENDS Integers
VARIABLES n, g, h
Init == n = 0 /\ (g = 5 \/ h = 7) /\ g \in 1..400 /\ h \in 1..400
Next == n < 3 /\ n' = n + 1 /\ g + h < 15 /\ (g' = 5 \/ h' = 7) /\ g' \in {g, 500 + n, 5} /\ h' \in {7, 600 + n, h}
Inv == n < 3 \/ g + h < 1200
====
