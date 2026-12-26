---- MODULE ListedFilter ----
(* TLC looks for a value in a filter by its predicate. But once it has a list of the members, it compares the value with them, and that fails for a function on 0..2 and members on model values. Nobody uses Unused, but TLC works it
   out before the search, and lists Constant for that. *)
EXTENDS Integers, FiniteSets
CONSTANTS m1, m2, m3
VARIABLES n, x, y
Constant == {q \in [{m1, m2, m3} -> {1}] : \A z \in DOMAIN q : Cardinality({1}) = 1}
Unused == Constant # {}
Init == n = 0 /\ x \in [0..2 -> {1, 2}] /\ y = 0
Next == n < 40 /\ n' = n + 1 /\ x' = x /\ y' = (IF n = 35 /\ x \in Constant THEN 1 ELSE y)
====
