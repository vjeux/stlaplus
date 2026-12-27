---- MODULE TwoWaysMeet ----
\* compiler: -Dstla.compile.infer=false
(* Two ways through the initial predicate give a value to different variables, and then the same conditions come for both. What is left to do was found again by the variables that have a value, but only the first six of
   them counted. So the second way got the steps of the first one, and half of the initial states were missing. *)
EXTENDS Integers
VARIABLES a, b, c, d, e, f, g, h
Init == /\ (g = 5 \/ h = 7)
        /\ a = 0 /\ b = 0 /\ c = 0 /\ d = 0 /\ e = 0 /\ f = 0
        /\ g \in 1..2000 /\ h \in 1..2000
Next == UNCHANGED <<a, b, c, d, e, f, g, h>>
====
