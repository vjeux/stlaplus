---- MODULE FromOtherCode ----
(* A quantifier in the second part of the initial predicate, over a set with one number. TLC takes so long for it that code works it out. That was another piece of code than the one in which k is used: there, the
   register had something else, and y was wrong. *)
EXTENDS Integers, FiniteSets
VARIABLES a, b, x, y
Init == \/ x \in 1..1500 /\ a \in 1..2 /\ b = 0 /\ y = <<x, a, b>>
        \/ \E k \in {Cardinality({i \in 1..200000 : i % 3 = 1})} : x \in 1..300 /\ a \in 1..2 /\ b = 1 /\ y = <<x * 3 + a, x * 5 + b, k + x>>
Next == y[3] > 66667 /\ x < 5000 /\ x' = x + 5000 /\ UNCHANGED <<a, b, y>>
====
