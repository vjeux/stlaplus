---- MODULE SymmetryManyPlaces ----
(* A list that gets too long when all is added that the permutations make of its values: p is one of 4 x 50 values with a in the first place, and with b, c and d there these are 800. Then the value has a number. *)
EXTENDS Integers, FiniteSets, TLC
CONSTANTS a, b, c, d
VARIABLES n, p, r
Node == {a, b, c, d}
Init == n = 0 /\ p = <<a, a, 0>> /\ r = a
Next == n < 4 /\ n' = n + 1 /\ \E x \in Node, k \in 0..49 : (k < 3 \/ x = a) /\ p' = <<a, x, k>> /\ r' = (IF k = 1 THEN x ELSE r)
Sym == Permutations(Node)
====
